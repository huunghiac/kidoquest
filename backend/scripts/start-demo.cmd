@echo off
setlocal
cd /d "%~dp0\.."

docker start kidoquest-demo-mongo >nul 2>nul
if errorlevel 1 (
  docker run -d --name kidoquest-demo-mongo --restart unless-stopped -p 127.0.0.1:27018:27017 -v kidoquest-demo-mongo-data:/data/db mongo:8.0
  if errorlevel 1 (
    echo Could not start local MongoDB. Check that Docker Desktop is running.
    exit /b 1
  )
)

set "MONGODB_URI=mongodb://127.0.0.1:27018/kidoquest-demo"
set "KIDOQUEST_DEMO_MODE=1"
set "AI_PROVIDER=offline-demo"
set "AI_BASE_URL="
set "AI_MODEL=kidoquest-offline-demo-v1"
set "AI_API_KEY="
set "AZURE_SPEECH_REGION="
set "AZURE_SPEECH_KEY="
set "AZURE_SPEECH_VOICE="

echo Starting KidoQuest local demo at http://127.0.0.1:3000
echo Story generation and narration run locally; no AI or cloud API is called.
npm start
