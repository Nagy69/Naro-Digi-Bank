@echo off
rem One-click start of the mock CityController on port 8080.
rem Uses java on PATH, otherwise Android Studio's bundled JBR. Runs the source file directly (no javac needed).
cd /d "%~dp0"
set JAVA=java
where java >nul 2>nul || set JAVA="C:\Program Files\Android\Android Studio\jbr\bin\java.exe"
echo Starting MockCityController on http://localhost:8080 - keep this window open.
%JAVA% MockCityController.java 8080
pause
