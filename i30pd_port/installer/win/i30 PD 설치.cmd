@echo off
rem i30 PD dashboard installer. Double-click this file: one window with buttons, no numbers or Enter to type.
rem It runs files\gui.ps1 (WinForms) through Windows' own signed powershell.exe; gui.ps1 runs files\install.ps1 -Gui hidden.
rem The other scripts (the numbered menu, uninstall, diagnostics) are in the files folder; the window has the same buttons.
rem An older installer that updated itself left every file next to this one (no files folder yet): install.ps1 -Migrate moves them in first.
rem -WindowStyle Hidden hides this console as soon as PowerShell starts (a split-second flash is all cmd allows).
rem Everything is on one line so cmd never reads this file again after a self-update replaced it (or -Migrate removed its old copy).
(if not exist "%~dp0files\gui.ps1" if exist "%~dp0install.ps1" powershell -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File "%~dp0install.ps1" -Migrate) & powershell -NoProfile -STA -ExecutionPolicy Bypass -WindowStyle Hidden -File "%~dp0files\gui.ps1" & exit /b
