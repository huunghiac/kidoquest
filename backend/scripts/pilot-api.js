import { createPilotApp } from '../src/pilot.js';

const server = createPilotApp().listen(3002, '127.0.0.1', () => {
  console.log('KidoQuest pilot API: http://127.0.0.1:3002/pilot');
});
server.on('error', error => {
  console.error('Could not start pilot API:', error.code);
  process.exitCode = 1;
});