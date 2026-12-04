import json,subprocess,time,urllib.request,websocket,sys
pid=subprocess.check_output("adb shell pidof it.fast4x.riplay.debug",shell=True).decode().split()[0]
subprocess.run(f"adb forward tcp:9222 localabstract:webview_devtools_remote_{pid}",shell=True,check=True)
tabs=json.load(urllib.request.urlopen("http://127.0.0.1:9222/json"))
p=[t for t in tabs if t["type"]=="page"][0]
ws=websocket.create_connection(p["webSocketDebuggerUrl"],timeout=5,suppress_origin=True)
ws.send(json.dumps({"id":1,"method":"Runtime.evaluate","params":{"expression":'YouTubePlayerBridge.sendError("'+sys.argv[1]+'"); "sent"'}}))
print(ws.recv()[:200])
