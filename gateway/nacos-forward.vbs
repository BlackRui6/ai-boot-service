' nacos-forward.vbs —— 双击后台运行，无黑窗口
CreateObject("WScript.Shell").Run "cmd /c kubectl port-forward --address=127.0.0.1 svc/nacos-nodeport 30848:8848 31848:9848", 0
