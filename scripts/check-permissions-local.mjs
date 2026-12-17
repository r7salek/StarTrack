// Use only on a disposable synthetic database. No credentials or tokens are logged.
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';

const base = new URL(process.env.STARTRACK_API_URL);
assert.equal(base.hostname, '127.0.0.1');
assert.equal(base.protocol, 'http:');
const password = process.env.STARTRACK_BOOTSTRAP_ADMIN_PASSWORD;
const adminEmail = process.env.STARTRACK_BOOTSTRAP_ADMIN_EMAIL;
assert.ok(password && adminEmail?.endsWith('@startrack.test'));
const email = 'member-' + randomUUID() + '@startrack.test';

async function call(path, token, method = 'GET', expected = 200, body) {
  const response = await fetch(new URL(path, base), {
    redirect: 'error', method,
    headers: {'Content-Type':'application/json', ...(token ? {Authorization:'Bearer '+token} : {})},
    body: body && JSON.stringify(body)
  });
  assert.equal(response.status, expected, method+' '+path+' returned '+response.status);
  return response;
}
async function login(email) {
  const response = await call('/api/auth/signin', null, 'POST', 200, {email,password});
  const result = await response.json();
  assert.ok(result.accessToken);
  return result.accessToken;
}
assert.equal((await (await call('/api/session')).json()).mode,'local');
const admin = await login(adminEmail);
await call('/api/auth/signup',null,'POST',200,{firstName:'Synthetic',lastName:'Tester',email,password,matchingPassword:password});
await call('/sybeUser/activate/'+email,admin,'PUT');
const user = await login(email);
const review = '/api/reviewer/access';
await call(review,null,'GET',401);
await call(review,user,'GET',403);
await call(review,admin,'GET',204);
await call('/sybeUser/roleUpdate/'+email+'/ROLE_REVIEWER',admin,'PUT');
await call(review,user,'GET',204);
await call('/sybeUser/userData',user,'GET',403);
const rows = await (await call('/sybeUser/userData',admin)).json();
assert.deepEqual(rows.filter(row => row.email === email).map(row => row.role),['ROLE_REVIEWER']);
await call('/sybeUser/roleUpdate/'+email+'/ROLE_USER',admin,'PUT');
await call(review,user,'GET',403);
await call('/sybeUser/deactivate/'+adminEmail,admin,'PUT',403);
await call('/sybeUser/deactivate/'+email,admin,'PUT');
await call('/api/user/me',user,'GET',401);
await call('/sybeUser/activate/'+email,admin,'PUT');
await call('/api/user/me',await login(email));
console.log('Passed local login, administrator, reviewer, user, role changes, deactivation and reactivation');
