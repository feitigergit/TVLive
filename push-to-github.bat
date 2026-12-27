@echo off
setlocal
cd /d "%~dp0"

echo === Push TVLive to GitHub ===
echo.
set "REPO="
set /p "REPO=Enter GitHub repo URL (https://github.com/USER/REPO.git): "
if not defined REPO goto :end

git remote get-url origin >nul 2>&1
if %errorlevel%==0 (
    git remote set-url origin "%REPO%"
) else (
    git remote add origin "%REPO%"
)

git push -u origin master
if errorlevel 1 (
    echo.
    echo [FAILED] When GitHub asks for a password, use a Personal Access Token ^(PAT^) with repo scope.
) else (
    echo.
    echo [OK] Pushed. GitHub Actions will build the APK automatically.
    echo      Open your repo on github.com -^> Actions -^> Build TVLive APK -^> Artifacts.
)
:end
endlocal
