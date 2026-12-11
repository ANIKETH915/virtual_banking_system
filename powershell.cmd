@echo off
set "JAVA_HOME=C:\Program Files\Java\jdk-23"
set "PATH=C:\Program Files\Java\jdk-23\bin;C:\Windows\System32;C:\Windows;C:\Windows\System32\Wbem;C:\Windows\System32\WindowsPowerShell\v1.0;%PATH%"
C:\Windows\System32\WindowsPowerShell\v1.0\powershell.exe -NoProfile %*
