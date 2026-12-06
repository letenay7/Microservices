@echo off

@rem build the module .jar executables
call mvnw clean package -DskipTests
if %errorlevel% neq 0 exit /b %errorlevel%

@rem start the containers
docker compose up -d --build

