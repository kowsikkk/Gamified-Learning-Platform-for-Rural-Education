#!/usr/bin/env bash
# ==============================================================================
# EduQuest - Gamified Learning Platform for Rural Education
# One-Click Local Deployment Script for Linux / Unix
# ==============================================================================

echo "=============================================================================="
echo "Starting EduQuest Platform Deployment..."
echo "=============================================================================="

if ! command -v docker &> /dev/null; then
    echo "[ERROR] Docker is not installed or not in PATH."
    echo "Please install Docker or run with Maven and Node.js."
    exit 1
fi

echo "[1/3] Building and launching containers with Docker Compose..."
docker-compose up --build -d

echo "=============================================================================="
echo "[SUCCESS] EduQuest Platform is now running!"
echo "=============================================================================="
echo "- Frontend PWA:   http://localhost"
echo "- Backend REST:   http://localhost:8080"
echo "- Database:       localhost:3306"
echo "=============================================================================="
