import { createHash, createHmac, randomBytes, randomInt, scrypt, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';
import express from 'express';
import mongoose from 'mongoose';
import { OAuth2Client } from 'google-auth-library';
import nodemailer from 'nodemailer';

const derive = promisify(scrypt);
const hash = value => createHash('sha256').update(value).digest('hex');
const escapeHtml = value => value.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#39;');
const nonBlank = value => typeof value === 'string' && value.trim() ? value.trim() : undefined;
const validEmail = value => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value);
const token = () => randomBytes(32).toString('base64url');
const validToken = value => typeof value === 'string' && /^[A-Za-z0-9_-]{43}$/.test(value);
const validVerificationCode = value => typeof value === 'string' && /^\d{4}$/.test(value);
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
  const smtpHost = options.smtpHost ?? process.env.SMTP_HOST;
  const smtpPort = Number(options.smtpPort ?? process.env.SMTP_PORT ?? 587);
  const smtpSecure = (options.smtpSecure ?? process.env.SMTP_SECURE) === true ||
    (options.smtpSecure ?? process.env.SMTP_SECURE) === 'true' || smtpPort === 465;
  const smtpFrom = options.smtpFrom ?? process.env.SMTP_FROM;
  const smtpUser = options.smtpUser ?? process.env.SMTP_USER;
  const smtpPass = options.smtpPass ?? process.env.SMTP_PASS;
  const smtpTransport = options.smtpTransport ?? (smtpHost && smtpFrom && Number.isInteger(smtpPort) && smtpPort > 0
    ? nodemailer.createTransport({
      host: smtpHost, port: smtpPort, secure: smtpSecure,
      ...(smtpUser && smtpPass ? { auth: { user: smtpUser, pass: smtpPass } } : {}),
    })
    : null);
  const sendPasswordResetEmail = options.sendPasswordResetEmail ?? (smtpTransport
    ? async ({ to, temporaryPassword }) => smtpTransport.sendMail({
      from: smtpFrom,
      to,
      subject: 'Mật khẩu mới KidoQuest',
      text: `Mật khẩu mới để đăng nhập KidoQuest: ${temporaryPassword}\n\nNếu bạn không yêu cầu đổi mật khẩu, hãy bỏ qua email này và liên hệ nhóm hỗ trợ.`,
      html: `<p>Mật khẩu mới để đăng nhập KidoQuest:</p><p style="font-size:20px;font-weight:bold;letter-spacing:1px">${escapeHtml(temporaryPassword)}</p><p>Nếu bạn không yêu cầu đổi mật khẩu, hãy bỏ qua email này và liên hệ nhóm hỗ trợ.</p>`,
    })
    : null);
  const sendEmailVerification = options.sendEmailVerification ?? (smtpTransport
    ? async ({ to, code }) => smtpTransport.sendMail({
      from: smtpFrom,
      to,
      subject: 'Mã kích hoạt tài khoản KidoQuest',
      text: `Mã kích hoạt tài khoản KidoQuest của bạn là: ${code}\n\nMã có hiệu lực trong 10 phút. Nếu bạn không tạo tài khoản, hãy bỏ qua email này.`,
      html: `<p>Mã kích hoạt tài khoản KidoQuest của bạn là:</p><p style="font-size:32px;font-weight:bold;letter-spacing:8px">${escapeHtml(code)}</p><p>Mã có hiệu lực trong 10 phút. Nếu bạn không tạo tài khoản, hãy bỏ qua email này.</p>`,
    })
    : null);
  const googleClient = googleClientId ? new OAuth2Client(googleClientId) : null;
  const userSchema = new Schema({
    email: { type: String, required: true, unique: true },
    emailVerified: { type: Boolean, default: true },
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
  const emailVerificationSchema = new Schema({
    userId: { type: Schema.Types.ObjectId, required: true },
    tokenHash: { type: String, required: true, unique: true },
    expiresAt: { type: Date, required: true },
    attempts: { type: Number, default: 0 },
  }, { autoCreate: false, autoIndex: false });
  emailVerificationSchema.index({ expiresAt: 1 }, { expireAfterSeconds: 0 });
  emailVerificationSchema.index({ userId: 1 });
  const User = connection.models.AuthUser ?? connection.model('AuthUser', userSchema);
  const Session = connection.models.AuthSession ?? connection.model('AuthSession', sessionSchema);
  const EmailVerification = connection.models.AuthEmailVerification ?? connection.model('AuthEmailVerification', emailVerificationSchema);
  let initialized = false;

  async function initialize() {
    // Wait for unique indexes before serving signup or refresh.
    await Promise.all([User.createIndexes(), Session.createIndexes(), EmailVerification.createIndexes()]);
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
  router.use(express.urlencoded({ extended: false, limit: '4kb' }));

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

  const recoveryWindows = new Map();
  function limitRecovery(req, res, next) {
    const now = Date.now();
    for (const [ip, window] of recoveryWindows) if (window.until <= now) recoveryWindows.delete(ip);
    let window = recoveryWindows.get(req.ip);
    if (!window && recoveryWindows.size < 1000) {
      window = { until: now + 60_000, count: 0 };
      recoveryWindows.set(req.ip, window);
    }
    if (!window || window.count >= 5) {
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

  async function sendVerificationCode(user) {
    const code = String(randomInt(0, 10_000)).padStart(4, '0');
    const codeHash = hash(`${user.id}:${code}`);
    await EmailVerification.deleteMany({ userId: user.id });
    const verification = await EmailVerification.create({
      userId: user.id,
      tokenHash: codeHash,
      expiresAt: new Date(Date.now() + 10 * 60_000),
      attempts: 0,
    });
    try {
      await sendEmailVerification({ to: user.email, code });
    } catch (error) {
      await EmailVerification.deleteOne({ _id: verification.id });
      throw error;
    }
  }

  async function consumeEmailVerification(email, code) {
    if (!validVerificationCode(code)) return false;
    const user = await User.findOne({ email, emailVerified: false });
    if (!user) return false;
    let verification = await EmailVerification.findOne({
      userId: user.id, expiresAt: { $gt: new Date() },
    });
    if (!verification) return false;
    const attempts = verification.attempts ?? 0;
    if (attempts >= 5) return false;
    const codeHash = hash(`${user.id}:${code}`);
    if (verification.tokenHash !== codeHash) {
      const attempted = await EmailVerification.updateOne(
        { _id: verification.id, attempts },
        { $inc: { attempts: 1 } },
      );
      if (attempted.modifiedCount === 1 && attempts + 1 >= 5) {
        await EmailVerification.deleteOne({ _id: verification.id });
      }
      return false;
    }
    verification = await EmailVerification.findOneAndDelete({
      _id: verification.id,
      tokenHash: codeHash,
      expiresAt: { $gt: new Date() },
      attempts: { $lt: 5 },
    });
    if (!verification) return false;
    const updated = await User.updateOne(
      { _id: verification.userId, email, emailVerified: false },
      { $set: { emailVerified: true } },
    );
    if (updated.modifiedCount !== 1) return false;
    await EmailVerification.deleteMany({ userId: verification.userId });
    return true;
  }

  router.post('/signup', limitCredentials, limitRecovery, async (req, res) => {
    const input = credentials(req, res, true);
    if (!input) return;
    if (!sendEmailVerification) {
      return fail(req, res, 503, 'EMAIL_UNAVAILABLE', 'Dịch vụ gửi email chưa được cấu hình.', true);
    }
    const salt = randomBytes(16);
    const passwordHash = await derive(input.password, salt, 64);
    let user;
    try {
      user = await User.create({ email: input.email, salt, passwordHash, emailVerified: false });
    } catch (error) {
      if (error.code !== 11000) throw error;
      const pendingUser = await User.findOne({ email: input.email, emailVerified: false, passwordHash: { $exists: true } });
      if (pendingUser) {
        try {
          await sendVerificationCode(pendingUser);
          return res.status(202).json({
            status: 'verification_required',
            email: pendingUser.email,
            message: 'Tài khoản đang chờ xác minh. Một mã kích hoạt mới đã được gửi đến email.',
          });
        } catch (deliveryError) {
          console.error('Email verification delivery:', deliveryError.name);
          return fail(req, res, 503, 'EMAIL_UNAVAILABLE', 'Chưa gửi được email xác minh. Hãy thử lại sau.', true);
        }
      }
      return fail(req, res, 409, 'EMAIL_EXISTS', 'Email đã được đăng ký.');
    }
    try {
      await sendVerificationCode(user);
    } catch (error) {
      await Promise.all([
        EmailVerification.deleteMany({ userId: user.id }),
        User.deleteOne({ _id: user.id, emailVerified: false }),
      ]);
      console.error('Email verification delivery:', error.name);
      return fail(req, res, 503, 'EMAIL_UNAVAILABLE', 'Chưa gửi được email xác minh. Hãy thử lại sau.', true);
    }
    res.status(202).json({
      status: 'verification_required',
      email: user.email,
      message: 'Nhập mã kích hoạt 4 chữ số đã gửi đến email trong vòng 10 phút để hoàn tất đăng ký.',
    });
  });

  router.post('/signin', limitCredentials, async (req, res) => {
    const input = credentials(req, res, false);
    if (!input) return;
    const user = await User.findOne({ email: input.email });
    const passwordHash = await derive(input.password, user?.salt ?? dummySalt, 64);
    const matched = timingSafeEqual(user?.passwordHash ?? dummyHash, passwordHash);
    if (!user || !matched) return fail(req, res, 401, 'INVALID_CREDENTIALS', 'Email hoặc mật khẩu không đúng.');
    if (user.emailVerified !== true) {
      return fail(req, res, 403, 'EMAIL_NOT_VERIFIED', 'Hãy xác minh email bằng mã đã gửi trước khi đăng nhập.');
    }
    await signInResponse(res, user, 200);
  });

  router.post('/email/verify', limitRecovery, async (req, res) => {
    const email = typeof req.body?.email === 'string' ? req.body.email.trim().toLowerCase() : '';
    const code = req.body?.code;
    if (email.length > 254 || !validEmail(email) || !validVerificationCode(code)) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Email hoặc mã xác minh 4 chữ số không hợp lệ.');
    }
    if (!await consumeEmailVerification(email, code)) {
      return fail(req, res, 400, 'INVALID_VERIFICATION_CODE', 'Mã không đúng, đã hết hạn hoặc vượt quá số lần thử. Hãy yêu cầu gửi mã mới.');
    }
    res.json({ status: 'verified', email, message: 'Email đã được xác minh. Bạn có thể đăng nhập.' });
  });

  router.post('/email/resend-verification', limitRecovery, async (req, res) => {
    const email = typeof req.body?.email === 'string' ? req.body.email.trim().toLowerCase() : '';
    if (email.length > 254 || !validEmail(email)) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Email không hợp lệ.');
    }
    if (!sendEmailVerification) {
      return fail(req, res, 503, 'EMAIL_UNAVAILABLE', 'Dịch vụ gửi email chưa được cấu hình.', true);
    }
    const user = await User.findOne({ email, emailVerified: false });
    if (user) {
      try {
        await sendVerificationCode(user);
      } catch (error) {
        console.error('Email verification delivery:', error.name);
      }
    }
    res.status(202).json({
      status: 'accepted',
      message: 'Nếu tài khoản cần xác minh, một mã kích hoạt mới sẽ được gửi đến hộp thư.',
    });
  });

  router.post('/password/forgot', limitRecovery, async (req, res) => {
    const email = typeof req.body?.email === 'string' ? req.body.email.trim().toLowerCase() : '';
    if (email.length > 254 || !validEmail(email)) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Email không hợp lệ.');
    }
    if (!sendPasswordResetEmail) {
      return fail(req, res, 503, 'EMAIL_UNAVAILABLE', 'Dịch vụ gửi email chưa được cấu hình.', true);
    }
    const user = await User.findOne({ email, passwordHash: { $exists: true } });
    if (user) {
      const temporaryPassword = randomBytes(12).toString('base64url');
      const salt = randomBytes(16);
      const passwordHash = await derive(temporaryPassword, salt, 64);
      let emailSent = false;
      try {
        const changed = await User.updateOne(
          { _id: user.id },
          { $set: { salt, passwordHash } },
        );
        if (changed.modifiedCount !== 1) throw new Error('Password reset update failed.');
        await sendPasswordResetEmail({ to: user.email, temporaryPassword });
        emailSent = true;
      } catch (error) {
        try {
          await User.updateOne(
            { _id: user.id, passwordHash },
            { $set: { salt: user.salt, passwordHash: user.passwordHash } },
          );
        } catch (rollbackError) {
          console.error('Password reset rollback:', rollbackError.name);
        }
        console.error('Password reset email:', error.name);
      }
      if (emailSent) {
        await Session.deleteMany({ userId: user.id });
      }
    }
    res.status(202).json({
      status: 'accepted',
      message: 'Nếu email thuộc tài khoản có mật khẩu, hướng dẫn đặt lại sẽ được gửi đến hộp thư.',
    });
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
        { $set: {
          [field]: identity.subject,
          displayName: existingEmail.displayName || identity.displayName,
        } },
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

  router.post('/password/change', limitRecovery, requireAuth, async (req, res) => {
    const body = req.body;
    const currentPassword = body?.currentPassword;
    const newPassword = body?.newPassword;
    if (!body || Array.isArray(body) || Object.keys(body).length !== 2 ||
        typeof currentPassword !== 'string' || !currentPassword.length || Buffer.byteLength(currentPassword) > 256 ||
        typeof newPassword !== 'string' || [...newPassword].length < 8 || Buffer.byteLength(newPassword) > 256) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Mật khẩu hiện tại hoặc mật khẩu mới không hợp lệ. Mật khẩu mới cần ít nhất 8 ký tự.');
    }
    if (currentPassword === newPassword) {
      return fail(req, res, 400, 'PASSWORD_UNCHANGED', 'Mật khẩu mới phải khác mật khẩu hiện tại.');
    }
    const user = await User.findOne({ _id: req.auth.ownerId });
    if (!user || !Buffer.isBuffer(user.salt) || !Buffer.isBuffer(user.passwordHash)) {
      return fail(req, res, 409, 'PASSWORD_CHANGE_UNAVAILABLE', 'Tài khoản này chưa có mật khẩu để đổi.');
    }
    const currentHash = await derive(currentPassword, user.salt, 64);
    if (!timingSafeEqual(user.passwordHash, currentHash)) {
      return fail(req, res, 400, 'INVALID_CURRENT_PASSWORD', 'Mật khẩu hiện tại không đúng.');
    }
    const salt = randomBytes(16);
    const passwordHash = await derive(newPassword, salt, 64);
    const changed = await User.updateOne(
      { _id: user.id, passwordHash: user.passwordHash },
      { $set: { salt, passwordHash } },
    );
    if (changed.modifiedCount !== 1) {
      return fail(req, res, 409, 'PASSWORD_CHANGED_CONCURRENTLY', 'Mật khẩu đã được thay đổi ở nơi khác. Hãy đăng nhập lại.');
    }
    await Session.deleteMany({ userId: user.id, _id: { $ne: req.auth.sessionId } });
    res.json({ status: 'changed', message: 'Đổi mật khẩu thành công.' });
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
