' Starts SoapUI through soapui.bat without showing a console window.
' Arguments (for example a project file) are passed on to SoapUI.
Set shell = CreateObject("WScript.Shell")
Set fso = CreateObject("Scripting.FileSystemObject")
binDir = fso.GetParentFolderName(WScript.ScriptFullName)
args = ""
For Each a In WScript.Arguments
    args = args & " """ & a & """"
Next
shell.Run "cmd.exe /c """"" & binDir & "\soapui.bat""" & args & """", 0, False
