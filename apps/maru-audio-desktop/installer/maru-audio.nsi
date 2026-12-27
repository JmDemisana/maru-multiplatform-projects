!include "MUI2.nsh"

!ifndef APP_VERSION
  !define APP_VERSION "Release 3"
!endif
!ifndef DIST_DIR
  !define DIST_DIR "..\build\compose\binaries\main\app\Maru Audio"
!endif
!ifndef OUT_FILE
  !define OUT_FILE "MaruAudio-rotator-x64-setup.exe"
!endif

Name "Maru Audio ${APP_VERSION}"
OutFile "${OUT_FILE}"
InstallDir "$LOCALAPPDATA\Programs\Maru Audio"
InstallDirRegKey HKCU "Software\Maru\MaruAudio" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
Unicode true

!define MUI_ICON "..\src\main\resources\icon.ico"
!define MUI_UNICON "..\src\main\resources\icon.ico"
!define MUI_ABORTWARNING

!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"

Section "Install"
  ; Gracefully stop any running KMP Maru Audio or legacy Tauri MAudio process before replacing files
  nsExec::ExecToLog 'taskkill /F /IM "Maru Audio.exe"'
  nsExec::ExecToLog 'taskkill /F /IM "maudio-smtc.exe"'
  nsExec::ExecToLog 'taskkill /F /IM "maudio-windows.exe"'
  nsExec::ExecToLog 'taskkill /F /IM "MAudio.exe"'
  Sleep 450

  ; Wipe stale app/runtime jars from older builds so hashed classpath artifacts never collide
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"

  SetOutPath "$INSTDIR"
  File /r "${DIST_DIR}\*.*"

  WriteRegStr HKCU "Software\Maru\MaruAudio" "InstallDir" "$INSTDIR"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio" "DisplayName" "Maru Audio"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio" "Publisher" "Maru"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio" "DisplayIcon" "$INSTDIR\Maru Audio.exe"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio" "NoModify" 1
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio" "NoRepair" 1

  CreateDirectory "$SMPROGRAMS\Maru Audio"
  CreateShortcut "$SMPROGRAMS\Maru Audio\Maru Audio.lnk" "$INSTDIR\Maru Audio.exe" "" "$INSTDIR\Maru Audio.exe" 0
  CreateShortcut "$DESKTOP\Maru Audio.lnk" "$INSTDIR\Maru Audio.exe" "" "$INSTDIR\Maru Audio.exe" 0

  WriteUninstaller "$INSTDIR\Uninstall.exe"
SectionEnd

Section "Uninstall"
  nsExec::ExecToLog 'taskkill /F /IM "Maru Audio.exe"'
  nsExec::ExecToLog 'taskkill /F /IM "maudio-smtc.exe"'
  Sleep 350

  Delete "$DESKTOP\Maru Audio.lnk"
  RMDir /r "$SMPROGRAMS\Maru Audio"
  RMDir /r "$INSTDIR"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MaruAudio"
  DeleteRegKey HKCU "Software\Maru\MaruAudio"
SectionEnd
