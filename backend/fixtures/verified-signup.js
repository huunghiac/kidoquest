import assert from 'node:assert/strict';

export function createSignupFixture() {
  const codes = new Map();

  return {
    async sendEmailVerification({ to, code }) {
      codes.set(to, code);
    },
    async signup(request, name) {
      const email = `${name}@example.com`;
      const data = { email, password: 'test-password' };
      const pending = await request('/auth/signup', { method: 'POST', data });
      assert.equal(pending.status, 202, 'Signup must request email verification');
      const code = codes.get(email);
      assert.match(code ?? '', /^\d{4}$/, 'Signup must send a verification code');
      const verified = await request('/auth/email/verify', { method: 'POST', data: { email, code } });
      assert.equal(verified.status, 200, 'Verification must accept the emailed code');
      codes.delete(email);
      const signedIn = await request('/auth/signin', { method: 'POST', data });
      assert.equal(signedIn.status, 200, 'Signin must accept the verified account');
      return signedIn.json();
    },
  };
}
