!include "MUI2.nsh"

!ifndef APP_VERSION
  !define APP_VERSION "Release 1"
!endif
!ifndef DIST_DIR
  !define DIST_DIR "..\build\compose\binaries\main\app\Nanami Review"
!endif
!ifndef OUT_FILE
  !define OUT_FILE "NanamiReview-rotator-x64-setup.exe"
!endif

Name "Nanami Review ${APP_VERSION}"
OutFile "${OUT_FILE}"
InstallDir "$LOCALAPPDATA\Programs\Nanami Review"
InstallDirRegKey HKCU "Software\Maru\NanamiReview" "InstallDir"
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
  nsExec::ExecToLog 'taskkill /F /IM "Nanami Review.exe"'
  Sleep 450

  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"

  SetOutPath "$INSTDIR"
  File /r "${DIST_DIR}\*.*"

  WriteRegStr HKCU "Software\Maru\NanamiReview" "InstallDir" "$INSTDIR"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview" "DisplayName" "Nanami Review"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview" "Publisher" "Maru"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview" "DisplayIcon" "$INSTDIR\Nanami Review.exe"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview" "NoModify" 1
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview" "NoRepair" 1

  CreateDirectory "$SMPROGRAMS\Nanami Review"
  CreateShortcut "$SMPROGRAMS\Nanami Review\Nanami Review.lnk" "$INSTDIR\Nanami Review.exe" "" "$INSTDIR\Nanami Review.exe" 0
  CreateShortcut "$DESKTOP\Nanami Review.lnk" "$INSTDIR\Nanami Review.exe" "" "$INSTDIR\Nanami Review.exe" 0

  WriteUninstaller "$INSTDIR\Uninstall.exe"
SectionEnd

Section "Uninstall"
  nsExec::ExecToLog 'taskkill /F /IM "Nanami Review.exe"'
  Sleep 350

  Delete "$DESKTOP\Nanami Review.lnk"
  RMDir /r "$SMPROGRAMS\Nanami Review"
  RMDir /r "$INSTDIR"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NanamiReview"
  DeleteRegKey HKCU "Software\Maru\NanamiReview"
SectionEnd
