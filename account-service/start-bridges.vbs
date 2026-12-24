Set ws = CreateObject("Wscript.Shell")
ws.Run "cmd /c minikube start", 0, False
WScript.Sleep 30000
ws.Run "cmd /c E:\project\proj_es\pf-loop.bat account-app 19090:18088", 0, False
ws.Run "cmd /c E:\project\proj_es\pf-loop.bat mysql 13306:3306", 0, False
ws.Run "cmd /c E:\project\proj_es\pf-loop.bat redis 16379:6379", 0, False
