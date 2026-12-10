; Windows installer for SoapUI with a bundled Java runtime.
; Built by build-windows-installer.sh, which passes:
;   LABEL    release label shown to users, e.g. 5.10.2-beta.1
;   SRCDIR   staged installation tree (the windows-bin zip contents plus a jre folder)
;   ICON     application icon (.ico)
;   OUTFILE  installer to write
; Installs per user (no administrator rights needed) under %LOCALAPPDATA%\Programs.

Unicode true
SetCompressor /SOLID lzma

!include "MUI2.nsh"
!include "x64.nsh"

!define UNINSTALL_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\SoapUI-${LABEL}"
!define MENU_DIR "$SMPROGRAMS\SoapUI ${LABEL}"

Name "SoapUI ${LABEL}"
OutFile "${OUTFILE}"
RequestExecutionLevel user
InstallDir "$LOCALAPPDATA\Programs\SoapUI-${LABEL}"
InstallDirRegKey HKCU "${UNINSTALL_KEY}" "InstallLocation"
BrandingText "SoapUI ${LABEL}"

!define MUI_ICON "${ICON}"
!define MUI_UNICON "${ICON}"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN
!define MUI_FINISHPAGE_RUN_TEXT "Start SoapUI"
!define MUI_FINISHPAGE_RUN_FUNCTION LaunchSoapUI

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_LICENSE "${SRCDIR}/LICENSE.txt"
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"

Function .onInit
    ${IfNot} ${RunningX64}
        MessageBox MB_ICONSTOP "SoapUI ${LABEL} needs 64-bit Windows."
        Abort
    ${EndIf}
FunctionEnd

Function LaunchSoapUI
    Exec '"$SYSDIR\wscript.exe" "$INSTDIR\bin\SoapUI.vbs"'
FunctionEnd

Section "SoapUI (required)" SecMain
    SectionIn RO
    SetOutPath "$INSTDIR"
    File /r "${SRCDIR}/*.*"
    File "/oname=SoapUI.ico" "${ICON}"
    WriteUninstaller "$INSTDIR\Uninstall.exe"

    ; shortcuts start in bin, like soapui.bat
    SetOutPath "$INSTDIR\bin"
    CreateDirectory "${MENU_DIR}"
    CreateShortcut "${MENU_DIR}\SoapUI ${LABEL}.lnk" "$SYSDIR\wscript.exe" '"$INSTDIR\bin\SoapUI.vbs"' "$INSTDIR\SoapUI.ico"
    CreateShortcut "${MENU_DIR}\Uninstall SoapUI ${LABEL}.lnk" "$INSTDIR\Uninstall.exe"

    WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayName" "SoapUI ${LABEL}"
    WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayVersion" "${LABEL}"
    WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayIcon" "$INSTDIR\SoapUI.ico"
    WriteRegStr HKCU "${UNINSTALL_KEY}" "InstallLocation" "$INSTDIR"
    WriteRegStr HKCU "${UNINSTALL_KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
    WriteRegDWORD HKCU "${UNINSTALL_KEY}" "NoModify" 1
    WriteRegDWORD HKCU "${UNINSTALL_KEY}" "NoRepair" 1
SectionEnd

Section "Desktop shortcut" SecDesktop
    SetOutPath "$INSTDIR\bin"
    CreateShortcut "$DESKTOP\SoapUI ${LABEL}.lnk" "$SYSDIR\wscript.exe" '"$INSTDIR\bin\SoapUI.vbs"' "$INSTDIR\SoapUI.ico"
SectionEnd

Section "Uninstall"
    Delete "$DESKTOP\SoapUI ${LABEL}.lnk"
    RMDir /r "${MENU_DIR}"
    ; only what the installer put there, so a custom install folder never loses unrelated files
    RMDir /r "$INSTDIR\bin"
    RMDir /r "$INSTDIR\lib"
    RMDir /r "$INSTDIR\jre"
    RMDir /r "$INSTDIR\licenses"
    RMDir /r "$INSTDIR\Tutorials"
    RMDir /r "$INSTDIR\wsi-test-tools"
    Delete "$INSTDIR\*.md"
    Delete "$INSTDIR\*.txt"
    Delete "$INSTDIR\*.xml"
    Delete "$INSTDIR\SoapUI.ico"
    Delete "$INSTDIR\Uninstall.exe"
    RMDir "$INSTDIR"
    DeleteRegKey HKCU "${UNINSTALL_KEY}"
SectionEnd
