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
      const auth = createAuth(connection, {
        googleClientId: 'test-google-client',
        facebookAppId: 'test-facebook-app',
        facebookAppSecret: 'test-facebook-secret',
        googleCredentialVerifier: async credential => {
          if (credential === 'google-valid') {
            return { subject: 'google-subject', email: ' Test@example.com ', displayName: 'Google Name' };
          }
          return null;
        },
        facebookCredentialVerifier: async credential => {
          if (credential === 'facebook-valid') {
            return { subject: 'facebook-subject', email: 'facebook@example.com', displayName: 'Facebook Name' };
          }
          if (credential === 'facebook-collision') {
            return { subject: 'another-facebook-subject', email: 'test@example.com', displayName: 'Other Name' };
          }
          return null;
        },
      });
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
      const googleSignIn = await post('/social/google', { credential: 'google-valid' });
      assert.equal(googleSignIn.status, 200);
      const googleAccount = await googleSignIn.json();
      assert.equal(googleAccount.user.id, first.user.id);
      assert.equal(googleAccount.user.displayName, 'Google Name');
      assert.equal((await post('/social/google', { credential: 'invalid' })).status, 401);
      const facebookSignUp = await post('/social/facebook', { credential: 'facebook-valid' });
      assert.equal(facebookSignUp.status, 201);
      const facebookAccount = await facebookSignUp.json();
      assert.equal(facebookAccount.user.email, 'facebook@example.com');
      assert.equal(facebookAccount.user.displayName, 'Facebook Name');
      const facebookSignIn = await post('/social/facebook', { credential: 'facebook-valid' });
      assert.equal((await facebookSignIn.json()).user.id, facebookAccount.user.id);
      assert.equal((await post('/social/facebook', { credential: 'facebook-collision' })).status, 409);
      assert.equal((await post('/signin', {
        email: 'facebook@example.com', password: 'some-password',
      })).status, 401);
      assert.equal((await post('/social/google', { credential: 'x'.repeat(3073) })).status, 400);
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