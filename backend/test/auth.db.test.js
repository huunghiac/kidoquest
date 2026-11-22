import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { once } from 'node:events';
import test from 'node:test';
import mongoose from 'mongoose';
import express from 'express';
import { createApp } from '../src/app.js';
import { createAuth } from '../src/auth.js';

test('auth validates credentials, rotates tokens once and revokes the session',
  { skip: !process.env.MONGODB_TEST_URI }, async () => {
    const connection = mongoose.createConnection(process.env.MONGODB_TEST_URI, {
      dbName: 'kidoquest_auth_test_' + randomUUID().replaceAll('-', ''),
      serverSelectionTimeoutMS: 5000,
    });
    let server;
    try {
      const auth = createAuth(connection);
      const router = express.Router();
      router.use(auth.router);
      router.get('/test-owner', auth.requireAuth, (req, res) => res.json(req.auth.ownerId.toString()));
      server = createApp(async () => true, { router }).listen(0, '127.0.0.1');
      await once(server, 'listening');
      const base = 'http://127.0.0.1:' + server.address().port + '/api/v1/auth';
      const headers = token => token ? { Authorization: 'Bearer ' + token } : {};
      const post = (path, data, token) => fetch(base + path, {
        method: 'POST', headers: { ...headers(token), 'Content-Type': 'application/json' },
        body: JSON.stringify(data),
      });
      const me = token => fetch(base + '/test-owner', { headers: headers(token) });
      const input = { email: ' Test@example.com ', password: 'test password' };
      assert.equal((await post('/signup', input)).status, 503);
      await connection.asPromise();
      await auth.initialize();
      const signups = await Promise.all([post('/signup', input), post('/signup', input)]);
      assert.deepEqual(signups.map(response => response.status).sort(), [201, 409]);
      const first = await signups.find(response => response.status === 201).json();
      assert.equal(first.user.email, 'test@example.com');
      assert.deepEqual(Object.keys(first.user).sort(), ['email', 'id']);
      const storedUser = await connection.models.AuthUser.findById(first.user.id);
      assert.notEqual(storedUser.passwordHash.toString(), input.password);
      assert.equal((await post('/signin', { ...input, password: 'wrong password' })).status, 401);
      const signedIn = await post('/signin', input);
      assert.equal(signedIn.status, 200);
      const secondary = await signedIn.json();
      assert.equal(secondary.user.id, first.user.id);
      const refreshed = await Promise.all(Array.from({ length: 2 },
        () => post('/refresh', { refreshToken: first.refreshToken })));
      assert.deepEqual(refreshed.map(response => response.status).sort(), [200, 401]);
      const rotated = await refreshed.find(response => response.status === 200).json();
      assert.equal((await me(first.accessToken)).status, 401);
      assert.equal(await (await me(rotated.accessToken)).json(), first.user.id);
      assert.equal((await post('/logout', { refreshToken: secondary.refreshToken }, rotated.accessToken)).status, 401);
      assert.equal((await post('/logout', { refreshToken: rotated.refreshToken }, rotated.accessToken)).status, 204);
      assert.equal((await me(rotated.accessToken)).status, 401);
      assert.equal((await post('/refresh', { refreshToken: rotated.refreshToken })).status, 401);
      assert.equal((await me(secondary.accessToken)).status, 200);
      await connection.models.AuthSession.updateMany({}, { accessExpiresAt: new Date(0) });
      assert.equal((await me(secondary.accessToken)).status, 401);
      await connection.models.AuthSession.updateMany({}, { expiresAt: new Date(0) });
      assert.equal((await post('/refresh', { refreshToken: secondary.refreshToken })).status, 401);
    } finally {
      if (server) await new Promise(resolve => server.close(resolve));
      if (connection.readyState === 1) await connection.dropDatabase();
      await connection.close();
    }
  });