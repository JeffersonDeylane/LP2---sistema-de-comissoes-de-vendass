Option Explicit
Dim arquivos, pasta, comando, shell
Set arquivos = CreateObject("Scripting.FileSystemObject")
pasta = arquivos.GetParentFolderName(WScript.ScriptFullName)
comando = "powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File " & Chr(34) & pasta & "\scripts\iniciar-interface.ps1" & Chr(34)
Set shell = CreateObject("WScript.Shell")
shell.Run comando, 0, False
