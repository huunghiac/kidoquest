import { createHash, createHmac, randomBytes, scrypt, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';
import express from 'express';
import mongoose from 'mongoose';
import { OAuth2Client } from 'google-auth-library';

const derive = promisify(scrypt);
const hash = value => createHash('sha256').update(value).digest('hex');
const validEmail = value => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value);
const token = () => randomBytes(32).toString('base64url');
const validToken = value => typeof value === 'string' && /^[A-Za-z0-9_-]{43}$/.test(value);
const accessSeconds = 900;
const refreshMs = 7 * 24 * 60 * 60 * 1000;
const dummySalt = Buffer.alloc(16);
const dummyHash = Buffer.alloc(64);
const networkErrorCodes = new Set(['ECONNRESET', 'ENOTFOUND', 'EAI_AGAIN', 'ETIMEDOUT']);

class ProviderConfigurationError extends Error {}
class ProviderUnavailableError extends Error {}

export function createAuth(connection, options = {}) {
  const { Schema } = mongoose;
  const googleClientId = options.googleClientId ?? process.env.GOOGLE_CLIENT_ID;
  const facebookAppId = options.facebookAppId ?? process.env.FACEBOOK_APP_ID;
  const facebookAppSecret = options.facebookAppSecret ?? process.env.FACEBOOK_APP_SECRET;
  const googleClient = googleClientId ? new OAuth2Client(googleClientId) : null;
  const userSchema = new Schema({
    email: { type: String, required: true, unique: true },
    displayName: { type: String, trim: true },
    salt: Buffer,
    passwordHash: Buffer,
    googleSub: { type: String, unique: true, sparse: true },
    facebookId: { type: String, unique: true, sparse: true },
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
    res.status(status).json({
      user: {
        id: user.id,
        email: user.email,
        ...(user.displayName ? { displayName: user.displayName } : {}),
      },
      ...response,
    });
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

  async function verifyGoogleCredential(credential) {
    if (options.googleCredentialVerifier) return options.googleCredentialVerifier(credential);
    if (!googleClient || !googleClientId) throw new ProviderConfigurationError();
    try {
      const ticket = await googleClient.verifyIdToken({ idToken: credential, audience: googleClientId });
      const payload = ticket.getPayload();
      if (!payload?.sub || !payload.email || payload.email_verified !== true) return null;
      return {
        subject: payload.sub,
        email: payload.email,
        displayName: payload.name ?? '',
      };
    } catch (error) {
      if (networkErrorCodes.has(error?.code) || error?.response?.status >= 500 ||
          error?.response?.status === 429) {
        throw new ProviderUnavailableError();
      }
      return null;
    }
  }

  async function facebookGraphJson(url, options = {}) {
    let response;
    try {
      response = await fetch(url, { ...options, signal: AbortSignal.timeout(5000) });
    } catch (error) {
      if (error instanceof TypeError || error?.name === 'TimeoutError' || error?.name === 'AbortError') {
        throw new ProviderUnavailableError();
      }
      throw error;
    }
    if (response.status === 429 || response.status >= 500) throw new ProviderUnavailableError();
    let body;
    try {
      body = await response.json();
    } catch {
      throw new ProviderUnavailableError();
    }
    return { response, body };
  }

  async function verifyFacebookCredential(credential) {
    if (options.facebookCredentialVerifier) return options.facebookCredentialVerifier(credential);
    if (!facebookAppId || !facebookAppSecret) throw new ProviderConfigurationError();

    const appToken = `${facebookAppId}|${facebookAppSecret}`;
    const debugUrl = new URL('https://graph.facebook.com/debug_token');
    debugUrl.searchParams.set('input_token', credential);
    debugUrl.searchParams.set('access_token', appToken);
    const debug = await facebookGraphJson(debugUrl);
    const tokenInfo = debug.body?.data;
    if (!debug.response.ok) {
      console.warn(
        `[auth] Facebook token verification failed: debug_token HTTP ${debug.response.status}, ` +
          `providerCode=${debug.body?.error?.code ?? 'unknown'}`,
      );
      return null;
    }
    if (tokenInfo?.is_valid !== true) {
      console.warn('[auth] Facebook token verification failed: provider marked token invalid');
      return null;
    }
    if (tokenInfo.app_id !== facebookAppId) {
      console.warn('[auth] Facebook token verification failed: token App ID does not match backend App ID');
      return null;
    }
    if (typeof tokenInfo.user_id !== 'string') {
      console.warn('[auth] Facebook token verification failed: provider response has no user ID');
      return null;
    }

    const profileUrl = new URL('https://graph.facebook.com/me');
    profileUrl.searchParams.set('fields', 'id,name,email');
    profileUrl.searchParams.set(
      'appsecret_proof',
      createHmac('sha256', facebookAppSecret).update(credential).digest('hex'),
    );
    const profile = await facebookGraphJson(profileUrl, {
      headers: { Authorization: `Bearer ${credential}` },
    });
    const data = profile.body;
    if (!profile.response.ok) {
      console.warn(
        `[auth] Facebook profile verification failed: /me HTTP ${profile.response.status}, ` +
          `providerCode=${data?.error?.code ?? 'unknown'}`,
      );
      return null;
    }
    if (data?.id !== tokenInfo.user_id) {
      console.warn('[auth] Facebook profile verification failed: profile ID does not match token user ID');
      return null;
    }
    if (typeof data.email !== 'string') {
      const emailScopeGranted = Array.isArray(tokenInfo.scopes) && tokenInfo.scopes.includes('email');
      const returnedFields = Object.keys(data ?? {}).sort().join(',') || 'none';
      console.warn(
        `[auth] Facebook profile verification failed: provider returned no email; ` +
          `emailScopeGranted=${emailScopeGranted}, returnedFields=${returnedFields}`,
      );
      return null;
    }
    return { subject: data.id, email: data.email, displayName: data.name ?? '' };
  }

  async function socialSignIn(req, res, provider) {
    const credential = req.body?.credential;
    if (typeof credential !== 'string' || credential.length === 0 || credential.length > 3072) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Thông tin đăng nhập mạng xã hội không hợp lệ.');
    }

    const isGoogle = provider === 'google';
    const field = isGoogle ? 'googleSub' : 'facebookId';
    let identity;
    try {
      identity = await (isGoogle ? verifyGoogleCredential(credential) : verifyFacebookCredential(credential));
    } catch (error) {
      if (error instanceof ProviderConfigurationError) {
        return fail(req, res, 503, 'SOCIAL_AUTH_UNAVAILABLE', 'Đăng nhập mạng xã hội chưa được cấu hình.', true);
      }
      if (error instanceof ProviderUnavailableError) {
        return fail(req, res, 503, 'SOCIAL_PROVIDER_UNAVAILABLE', 'Không kết nối được dịch vụ đăng nhập.', true);
      }
      throw error;
    }

    if (!identity || typeof identity.subject !== 'string' || !identity.subject ||
        typeof identity.email !== 'string') {
      return fail(req, res, 401, 'INVALID_SOCIAL_CREDENTIAL', 'Thông tin đăng nhập không hợp lệ hoặc đã hết hạn.');
    }
    const email = identity.email.trim().toLowerCase();
    if (email.length > 254 || !validEmail(email)) {
      return fail(req, res, 401, 'INVALID_SOCIAL_PROFILE', 'Tài khoản mạng xã hội chưa cung cấp email hợp lệ.');
    }

    let user = await User.findOne({ [field]: identity.subject });
    if (user) return signInResponse(res, user, 200);

    const existingEmail = await User.findOne({ email });
    if (existingEmail && !isGoogle) {
      return fail(
        req, res, 409, 'SOCIAL_ACCOUNT_CONFLICT',
        'Email đã có tài khoản. Hãy đăng nhập bằng phương thức đã dùng trước đó.',
      );
    }

    if (existingEmail) {
      user = await User.findOneAndUpdate(
        { _id: existingEmail._id, [field]: { $exists: false } },
        { $set: { [field]: identity.subject, displayName: existingEmail.displayName || identity.displayName } },
        { new: true },
      );
      if (user) return signInResponse(res, user, 200);
      user = await User.findOne({ [field]: identity.subject });
      if (user) return signInResponse(res, user, 200);
      return fail(req, res, 409, 'SOCIAL_ACCOUNT_CONFLICT', 'Tài khoản đã liên kết với phương thức đăng nhập khác.');
    }

    try {
      user = await User.create({
        email,
        displayName: typeof identity.displayName === 'string' ? identity.displayName.trim() : '',
        [field]: identity.subject,
      });
    } catch (error) {
      if (error.code !== 11000) throw error;
      user = await User.findOne({ [field]: identity.subject });
      if (user) return signInResponse(res, user, 200);
      return fail(req, res, 409, 'SOCIAL_ACCOUNT_CONFLICT', 'Email đã có tài khoản. Hãy đăng nhập bằng phương thức đã dùng trước đó.');
    }
    return signInResponse(res, user, 201);
  }

  router.post('/social/google', limitCredentials, (req, res) => socialSignIn(req, res, 'google'));
  router.post('/social/facebook', limitCredentials, (req, res) => socialSignIn(req, res, 'facebook'));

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

  router.patch('/me', requireAuth, async (req, res) => {
    const body = req.body;
    if (!body || Array.isArray(body) || Object.keys(body).length !== 1 || !Object.hasOwn(body, 'displayName')) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Cần gửi tên hiển thị hợp lệ.');
    }
    const displayName = typeof body.displayName === 'string' ? body.displayName.trim().normalize('NFC') : '';
    if (!displayName || [...displayName].length > 40 || /[\p{Cc}\p{Cf}]/u.test(displayName)) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Tên hiển thị cần từ 1 đến 40 ký tự hợp lệ.');
    }
    const user = await User.findByIdAndUpdate(req.auth.ownerId, { $set: { displayName } }, { new: true });
    if (!user) return fail(req, res, 404, 'NOT_FOUND', 'Không tìm thấy tài khoản.');
    res.json({ user: { id: user.id, email: user.email, displayName: user.displayName } });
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
