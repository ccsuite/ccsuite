@echo off
rem Generates the FFM bindings of the Windows 11 taskbar route (ccsuite.taskbarslot.tray.win32.Tray32).
rem Needs: JEXTRACT = jextract 25 (jextract.bat), WINSDK_INCLUDE = ...\Windows Kits\10\Include\<version>, MSVC_INCLUDE = ...\VC\Tools\MSVC\<version>\include
if "%JEXTRACT%"=="" ( echo set JEXTRACT, WINSDK_INCLUDE and MSVC_INCLUDE first & exit /b 1 )
call "%JEXTRACT%" -I "%WINSDK_INCLUDE%\um" -I "%WINSDK_INCLUDE%\shared" -I "%WINSDK_INCLUDE%\ucrt" -I "%MSVC_INCLUDE%" --output ..\src\main\java --target-package ccsuite.taskbarslot.tray.win32 --header-class-name Tray32 --library user32 --library gdi32 --library kernel32 @tray-includes.txt win32_min.h
