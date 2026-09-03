@echo off
REM ==============================================================================
REM EduQuest - Gamified Learning Platform for Rural Education
REM One-Click Local Deployment Script for Windows
REM ==============================================================================

echo ==============================================================================
echo Starting EduQuest Platform Deployment...
echo ==============================================================================

docker --version >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Docker is not installed or not in PATH.
    echo Please install Docker Desktop or run manually using Maven and Node.js.
    echo.
    echo Manual Start Instructions:
    echo 1. Start MySQL on port 3306 (database: gamifiedplatform)
    echo 2. cd gamified-platform-backend ^&^& mvn spring-boot:run
    echo 3. cd gamified-platform-frontend ^&^& npm start
    pause
    exit /b 1
)

echo [1/3] Building and starting containers with Docker Compose...
docker-compose up --build -d

if %errorlevel% equ 0 (
    echo ==============================================================================
    echo [SUCCESS] EduQuest Platform is now successfully running!
    echo ==============================================================================
    echo - Web Application (Frontend PWA): http://localhost:3000 or http://localhost
    echo - Backend REST APIs:              http://localhost:8080
    echo - Swagger API Documentation:      http://localhost:8080/swagger-ui/index.html
    echo - MySQL Database:                 localhost:3306
    echo ==============================================================================
) else (
    echo [ERROR] Docker Compose failed to start the containers.
)

pause
