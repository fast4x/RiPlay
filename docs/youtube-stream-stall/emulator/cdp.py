#!/usr/bin/env python3
# Attach to the RiPlay WebView via DevTools; log console, errors, YT iframe network (videoplayback) for N seconds.
import json, sys, time, subprocess, urllib.request, websocket, re
DUR = int(sys.argv[1]) if len(sys.argv) > 1 else 90
UA = sys.argv[2] if len(sys.argv) > 2 else ""
pid = subprocess.check_output("adb shell pidof it.fast4x.riplay.debug", shell=True).decode().split()[0]
subprocess.run(f"adb forward tcp:9222 localabstract:webview_devtools_remote_{pid}", shell=True, check=True)
page=None
for _ in range(120):
    tabs = json.load(urllib.request.urlopen("http://127.0.0.1:9222/json"))
    c=[t for t in tabs if t.get("type") == "page"]
    if c: page=c[0]; break
    time.sleep(1)
if not page: print("no youtube page"); sys.exit(1)
print("page:", page["url"], "| ua:", json.load(urllib.request.urlopen("http://127.0.0.1:9222/json/version")).get("User-Agent"), flush=True)
ws = websocket.create_connection(page["webSocketDebuggerUrl"], timeout=1, suppress_origin=True)
mid = [0]; t0 = time.time()
def send(method, params=None, sid=None):
    mid[0] += 1; m = {"id": mid[0], "method": method, "params": params or {}}
    if sid: m["sessionId"] = sid
    ws.send(json.dumps(m)); return mid[0]
def ts(): return f"{time.time()-t0:6.1f}"
send("Runtime.enable"); send("Log.enable"); send("Network.enable")
if UA: send("Network.setUserAgentOverride", {"userAgent": UA}); print("UA override:", UA, flush=True)
seen_ua=[False]
send("Target.setAutoAttach", {"autoAttach": True, "waitForDebuggerOnStart": False, "flatten": True})
reqs = {}
import base64
def vint(b,i):
    b0=b[i]
    if b0<128: return b0,i+1
    if b0<192: return (b0&0x3f)+64*b[i+1],i+2
    if b0<224: return (b0&0x1f)+32*(b[i+1]+256*b[i+2]),i+3
    if b0<240: return (b0&0x0f)+16*(b[i+1]+256*(b[i+2]+256*b[i+3])),i+4
    return int.from_bytes(b[i+1:i+5],'little'),i+5
def pv(b):
    r=0;sh=0
    for k,x in enumerate(b):
        r|=(x&0x7f)<<sh; sh+=7
        if not x&0x80: return r,k+1
    return r,len(b)
def ump(b):
    i=0;out=[]
    try:
        while i<len(b):
            t,i=vint(b,i); n,i=vint(b,i); pl=b[i:i+n]; i+=n
            if t==58:
                f={};j=0
                while j<len(pl):
                    key,k=pv(pl[j:]); j+=k; v,k=pv(pl[j:]); j+=k; f[key>>3]=v
                out.append("SPS(status=%s,maxretries=%s)"%(f.get(1),f.get(2)))
            else: out.append(f"{t}:{n}")
    except Exception as e: out.append("ERR"+str(e))
    return out
pending={}
nameof={20:'MEDIA_HEADER',21:'MEDIA',22:'MEDIA_END',35:'NEXT_REQ_POLICY',43:'FORMAT_INIT',44:'SABR_REDIRECT',45:'SABR_ERROR',58:'SPS',59:'SABR_CTX_UPD',57:'RELOAD_PLAYER'}
sess = {}
while time.time() - t0 < DUR:
    try: raw = ws.recv()
    except websocket.WebSocketTimeoutException: continue
    except Exception as e: print(ts(), "ws closed", e); break
    m = json.loads(raw); meth = m.get("method"); p = m.get("params", {}); sid = m.get("sessionId")
    if meth == "Target.attachedToTarget":
        ti = p["targetInfo"]; s = p["sessionId"]; sess[s] = ti["url"][:70]
        print(ts(), "TARGET", ti["type"], ti["url"][:100], flush=True)
        for mm in ("Runtime.enable", "Log.enable", "Network.enable"): send(mm, sid=s)
        send("Target.setAutoAttach", {"autoAttach": True, "waitForDebuggerOnStart": False, "flatten": True}, sid=s)
    elif meth == "Runtime.consoleAPICalled":
        txt = " ".join(str(a.get("value", a.get("description", ""))) for a in p["args"])[:300]
        print(ts(), "CON", p["type"], txt, flush=True)
    elif meth == "Runtime.exceptionThrown":
        print(ts(), "EXC", json.dumps(p["exceptionDetails"])[:300], flush=True)
    elif meth == "Log.entryAdded":
        e = p["entry"]; print(ts(), "LOG", e["level"], e.get("source"), e["text"][:250], e.get("url", "")[:100], flush=True)
    elif meth == "Network.requestWillBeSent":
        u = p["request"]["url"]
        if "googlevideo" in u or "/youtubei/" in u or "api/stats" in u or "generate_204" in u:
            reqs[(sid, p["requestId"])] = (u, p["request"].get("method"), time.time())
            if "googlevideo" in u and not seen_ua[0]: seen_ua[0]=True; print(ts(), "REQ-UA", p["request"]["headers"].get("User-Agent"), flush=True)
            if "googlevideo" in u: print(ts(), "REQ", p["request"]["method"], re.sub(r"(sig|lsig|pot|n|ip)=[^&]+", r"\1=…", u)[:230], flush=True)
    elif m.get("id") in pending:
        t_,n_=pending.pop(m["id"])
        r=m.get("result")
        if r and r.get("body"):
            b=base64.b64decode(r["body"]) if r.get("base64Encoded") else r["body"].encode('latin1')
            parts=ump(b); 
            from collections import Counter
            c=Counter(); sps=[]
            for x in parts:
                if x.startswith("SPS"): sps.append(x)
                else:
                    tt,nn=x.split(":") if ":" in x else (x,0); c[nameof.get(int(tt),tt) if tt.isdigit() else tt]+=1
            print(t_,"UMP",n_,"B parts:",dict(c),*sps,flush=True)
    elif meth == "Network.responseReceived":
        k = (sid, p["requestId"])
        if k in reqs: print(ts(), "RSP", p["response"]["status"], p["response"].get("mimeType"), reqs[k][0][:60], flush=True)
    elif meth == "Network.loadingFinished":
        k = (sid, p["requestId"])
        if k in reqs:
            print(ts(), "FIN", p["encodedDataLength"], "bytes", reqs[k][0][:60], flush=True)
            if "googlevideo" in reqs[k][0]:
                i=send("Network.getResponseBody",{"requestId":p["requestId"]},sid); pending[i]=(ts(),p["encodedDataLength"])
    elif meth == "Network.loadingFailed":
        k = (sid, p["requestId"])
        if k in reqs: print(ts(), "FAIL", p.get("errorText"), reqs[k][0][:60], flush=True)
