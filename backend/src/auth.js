import { createHash, randomBytes, scrypt, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';
import express from 'express';
import mongoose from 'mongoose';

const derive = promisify(scrypt);
const hash = value => createHash('sha256').update(value).digest('hex');
const token = () => randomBytes(32).toString('base64url');
const validToken = value => typeof value === 'string' && /^[A-Za-z0-9_-]{43}$/.test(value);
const accessSeconds = 900;
const refreshMs = 7 * 24 * 60 * 60 * 1000;
const dummySalt = Buffer.alloc(16);
const dummyHash = Buffer.alloc(64);

export function createAuth(connection) {
  const { Schema } = mongoose;
  const userSchema = new Schema({
    email: { type: String, required: true, unique: true },
    salt: { type: Buffer, required: true },
    passwordHash: { type: Buffer, required: true },
  }, { timestamps: true, autoCreate: false, autoIndex: false });
  const sessionSchema = new Schema({
    userId: { type: Schema.Types.ObjectId, required: true },
    accessHash: { type: String, required: true, unique: true },
    refreshHash: { type: String, required: true, unique: true },
    accessExpiresAt: { type: Date, required: true },
    expiresAt: { type: Date, required: true, expires: 0 },
  }, { autoCreate: false, autoIndex: false });
  const User = connection.models.AuthUser ?? connection.model('AuthUser', userSchema);
  const Session = connection.models.AuthSession ?? connection.model('AuthSession', sessionSchema);
  let initialized = false;

  async function initialize() {
    // Wait for unique indexes before serving signup or refresh.
    await Promise.all([User.createIndexes(), Session.createIndexes()]);
    initialized = true;
  }

  const router = express.Router();
  const fail = (req, res, status, code, message, retryable = false) =>
    res.status(status).json({ error: { code, message, retryable }, requestId: req.requestId });
  const unauthorized = (req, res) =>
    fail(req, res, 401, 'UNAUTHORIZED', 'Phiên đăng nhập không hợp lệ hoặc đã hết hạn.');
  router.use((req, res, next) => {
    res.set('Cache-Control', 'no-store');
    if (!initialized || connection.readyState !== 1) {
      return fail(req, res, 503, 'AUTH_UNAVAILABLE', 'Xác thực tạm thời chưa sẵn sàng.', true);
    }
    next();
  });
  router.use(express.json({ limit: '4kb' }));

  // Small per-IP limit for credential endpoints. Express uses the peer address by default.
  const windows = new Map();
  function limitCredentials(req, res, next) {
    const now = Date.now();
    for (const [ip, window] of windows) if (window.until <= now) windows.delete(ip);
    let window = windows.get(req.ip);
    if (!window && windows.size < 1000) {
      window = { until: now + 60_000, count: 0 };
      windows.set(req.ip, window);
    }
    if (!window || window.count >= 20) {
      res.set('Retry-After', String(window ? Math.ceil((window.until - now) / 1000) : 60));
      return fail(req, res, 429, 'TOO_MANY_REQUESTS', 'Thử lại sau ít phút.', true);
    }
    window.count++;
    next();
  }

  function credentials(req, res, signup) {
    const email = typeof req.body?.email === 'string' ? req.body.email.trim().toLowerCase() : '';
    const password = req.body?.password;
    if (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) ||
        typeof password !== 'string' || !password.length || Buffer.byteLength(password) > 256 ||
        (signup && [...password].length < 8)) {
      fail(req, res, 400, 'INVALID_INPUT', 'Email hoặc mật khẩu không hợp lệ.');
      return null;
    }
    return { email, password };
  }

  function issue() {
    const accessToken = token();
    const refreshToken = token();
    return {
      response: { accessToken, refreshToken, expiresIn: accessSeconds },
      fields: {
        accessHash: hash(accessToken), refreshHash: hash(refreshToken),
        accessExpiresAt: new Date(Date.now() + accessSeconds * 1000),
      },
    };
  }

  async function signInResponse(res, user, status) {
    const { response, fields } = issue();
    await Session.create({ ...fields, userId: user.id, expiresAt: new Date(Date.now() + refreshMs) });
    res.status(status).json({ user: { id: user.id, email: user.email }, ...response });
  }

  router.post('/signup', limitCredentials, async (req, res) => {
    const input = credentials(req, res, true);
    if (!input) return;
    const salt = randomBytes(16);
    const passwordHash = await derive(input.password, salt, 64);
    let user;
    try {
      user = await User.create({ email: input.email, salt, passwordHash });
    } catch (error) {
      if (error.code !== 11000) throw error;
      return fail(req, res, 409, 'EMAIL_EXISTS', 'Email đã được đăng ký.');
    }
    await signInResponse(res, user, 201);
  });

  router.post('/signin', limitCredentials, async (req, res) => {
    const input = credentials(req, res, false);
    if (!input) return;
    const user = await User.findOne({ email: input.email });
    const passwordHash = await derive(input.password, user?.salt ?? dummySalt, 64);
    const matched = timingSafeEqual(user?.passwordHash ?? dummyHash, passwordHash);
    if (!user || !matched) return fail(req, res, 401, 'INVALID_CREDENTIALS', 'Email hoặc mật khẩu không đúng.');
    await signInResponse(res, user, 200);
  });

  router.post('/refresh', async (req, res) => {
    const refreshToken = req.body?.refreshToken;
    if (!validToken(refreshToken)) return unauthorized(req, res);
    const { response, fields } = issue();
    const updated = await Session.findOneAndUpdate(
      { refreshHash: hash(refreshToken), expiresAt: { $gt: new Date() } }, { $set: fields },
    );
    if (!updated) return unauthorized(req, res);
    res.json(response);
  });

  async function requireAuth(req, res, next) {
    if (!initialized || connection.readyState !== 1) {
      return fail(req, res, 503, 'AUTH_UNAVAILABLE', 'Xác thực tạm thời chưa sẵn sàng.', true);
    }
    const accessToken = req.get('Authorization')?.match(/^Bearer (\S+)$/i)?.[1];
    if (!validToken(accessToken)) return unauthorized(req, res);
    const now = new Date();
    const session = await Session.findOne({
      accessHash: hash(accessToken), accessExpiresAt: { $gt: now }, expiresAt: { $gt: now },
    });
    if (!session) return unauthorized(req, res);
    req.auth = { ownerId: session.userId, sessionId: session.id };
    next();
  }

  router.post('/logout', requireAuth, async (req, res) => {
    const refreshToken = req.body?.refreshToken;
    if (!validToken(refreshToken)) return unauthorized(req, res);
    const removed = await Session.deleteOne({ _id: req.auth.sessionId, refreshHash: hash(refreshToken) });
    if (!removed.deletedCount) return unauthorized(req, res);
    res.status(204).end();
  });

  router.use((error, req, res, next) => {
    if (error.status === 400 || error.status === 413) {
      return fail(req, res, error.status, 'INVALID_INPUT', 'JSON không hợp lệ hoặc quá lớn.');
    }
    next(error);
  });
  return { router, requireAuth, initialize };
}