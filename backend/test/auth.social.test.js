import assert from 'node:assert/strict';
import { once } from 'node:events';
import test from 'node:test';
import { createApp } from '../src/app.js';
import { createAuth } from '../src/auth.js';

function fakeConnection() {
  const users = [];
  const sessions = [];
  const User = {
    async createIndexes() {},
    async findOne(query) {
      return users.find(user => Object.entries(query).every(([key, value]) => user[key] === value)) ?? null;
    },
    async findOneAndUpdate(query, update) {
      const field = Object.keys(update.$set).find(key => key === 'googleSub' || key === 'facebookId');
      const user = users.find(candidate =>
        candidate._id === query._id && candidate[field] === undefined &&
        query[field]?.$exists === false,
      );
      if (!user) return null;
      Object.assign(user, update.$set);
      return user;
    },
    async create(fields) {
      if (users.some(user => user.email === fields.email)) {
        throw Object.assign(new Error('Duplicate email'), { code: 11000 });
      }
      const id = `user-${users.length + 1}`;
      const user = { _id: id, id, ...fields };
      users.push(user);
      return user;
    },
  };
  const Session = {
    async create(fields) {
      sessions.push(fields);
    },
    async createIndexes() {},
  };
  return {
    connection: { readyState: 1, models: { AuthUser: User, AuthSession: Session } },
    users,
    sessions,
  };
}

test('social sign-in verifies provider credentials, creates sessions and rejects email conflicts', async () => {
  const { connection, users, sessions } = fakeConnection();
  const auth = createAuth(connection, {
    googleCredentialVerifier: async credential => {
      if (credential === 'google-valid') {
        return { subject: 'google-sub', email: ' Google@example.com ', displayName: 'Google User' };
      }
      if (credential === 'google-link') {
        return { subject: 'google-link-sub', email: 'linked@example.com', displayName: 'Linked User' };
      }
      return null;
    },
    facebookCredentialVerifier: async credential => {
      if (credential === 'facebook-valid') {
        return { subject: 'facebook-sub', email: 'facebook@example.com', displayName: 'Facebook User' };
      }
      if (credential === 'facebook-collision') {
        return { subject: 'other-facebook-sub', email: 'google@example.com', displayName: 'Other User' };
      }
      return null;
    },
  });
  await auth.initialize();
  const server = createApp(async () => true, auth).listen(0, '127.0.0.1');
  await once(server, 'listening');

  try {
    const base = `http://127.0.0.1:${server.address().port}/api/v1/auth`;
    const post = (path, data) => fetch(base + path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(data),
    });

    const googleSignup = await post('/social/google', { credential: 'google-valid' });
    assert.equal(googleSignup.status, 201);
    const googleUser = await googleSignup.json();
    assert.equal(googleUser.user.email, 'google@example.com');
    assert.equal(googleUser.user.displayName, 'Google User');
    assert.equal((await post('/social/google', { credential: 'google-valid' })).status, 200);
    assert.equal((await post('/social/google', { credential: 'invalid' })).status, 401);

    const emailSignup = await post('/signup', {
      email: 'linked@example.com', password: 'a-valid-password',
    });
    const emailUser = await emailSignup.json();
    const linkedGoogle = await post('/social/google', { credential: 'google-link' });
    assert.equal(linkedGoogle.status, 200);
    assert.equal((await linkedGoogle.json()).user.id, emailUser.user.id);

    const facebookSignup = await post('/social/facebook', { credential: 'facebook-valid' });
    assert.equal(facebookSignup.status, 201);
    assert.equal((await post('/social/facebook', { credential: 'facebook-valid' })).status, 200);
    assert.equal((await post('/social/facebook', { credential: 'google-valid' })).status, 401);
    assert.equal((await post('/social/facebook', { credential: 'facebook-collision' })).status, 409);
    assert.equal((await post('/social/facebook', { credential: 'x'.repeat(3073) })).status, 400);
    assert.equal(users.length, 3);
    assert.equal(sessions.length, 6);
  } finally {
    await new Promise(resolve => server.close(resolve));
  }
});

test('social sign-in reports missing provider configuration without creating a session', async () => {
  const { connection, sessions } = fakeConnection();
  const auth = createAuth(connection, {
    googleClientId: '',
    facebookAppId: '',
    facebookAppSecret: '',
  });
  await auth.initialize();
  const server = createApp(async () => true, auth).listen(0, '127.0.0.1');
  await once(server, 'listening');

  try {
    const base = `http://127.0.0.1:${server.address().port}/api/v1/auth/social`;
    for (const provider of ['google', 'facebook']) {
      const response = await fetch(`${base}/${provider}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ credential: 'provider-credential' }),
      });
      assert.equal(response.status, 503);
      assert.equal((await response.json()).error.code, 'SOCIAL_AUTH_UNAVAILABLE');
    }
    assert.equal(sessions.length, 0);
  } finally {
    await new Promise(resolve => server.close(resolve));
  }
});
