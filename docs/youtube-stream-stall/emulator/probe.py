#!/usr/bin/env python3
# probe.py DUR [UA] [t:js ...]  -- log active-deck time/state each second; run JS at given times; print key console lines
import json,subprocess,time,urllib.request,websocket,sys
DUR=int(sys.argv[1]); UA=sys.argv[2] if len(sys.argv)>2 else ""
acts=sorted((float(a.split(":",1)[0]),a.split(":",1)[1]) for a in sys.argv[3:])
pid=subprocess.check_output("adb shell pidof it.fast4x.riplay.debug",shell=True).decode().split()[0]
subprocess.run(f"adb forward tcp:9223 localabstract:webview_devtools_remote_{pid}",shell=True,check=True)
for _ in range(60):
    tabs=json.load(urllib.request.urlopen("http://127.0.0.1:9223/json")); c=[t for t in tabs if t["type"]=="page"]
    if c: break
    time.sleep(1)
ws=websocket.create_connection(c[0]["webSocketDebuggerUrl"],timeout=0.5,suppress_origin=True)
n=[0]
def send(m,p=None):
    n[0]+=1; ws.send(json.dumps({"id":n[0],"method":m,"params":p or {}})); return n[0]
send("Runtime.enable")
if UA: send("Network.enable"); send("Network.setUserAgentOverride",{"userAgent":UA})
t0=time.time(); last=-1; ai=0
Q='(function(){try{var d=decks[activeDeckIndex];return JSON.stringify({t:+d.getCurrentTime().toFixed(1),s:d.getPlayerState(),v:(d.getVideoData()||{}).video_id,dur:d.getDuration()})}catch(e){return "ERR "+e}})()'
pend={}
while time.time()-t0<DUR:
    now=time.time()-t0
    while ai<len(acts) and now>=acts[ai][0]:
        print(f"{now:6.1f} ACT {acts[ai][1]}",flush=True); send("Runtime.evaluate",{"expression":acts[ai][1]}); ai+=1
    if int(now)!=last:
        last=int(now); pend[send("Runtime.evaluate",{"expression":Q})]=now
    try: m=json.loads(ws.recv())
    except Exception: continue
    if m.get("id") in pend: print(f"{pend.pop(m['id']):6.1f} {m['result']['result'].get('value')}",flush=True)
    elif m.get("method")=="Runtime.consoleAPICalled":
        txt=" ".join(str(a.get("value",a.get("description",""))) for a in m["params"]["args"])
        if any(k in txt for k in ("RESCUE","RECOVER","recover","error","Error","onError","seekTo","loadVideo")): print(f"{time.time()-t0:6.1f} CON {txt[:170]}",flush=True)
