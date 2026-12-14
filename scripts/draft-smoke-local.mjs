import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync } from 'node:fs';
import { requireVerificationProject } from './database-schema.mjs';

const [mode, project, stateFile] = process.argv.slice(2);
assert.ok(['before-restart', 'after-restart'].includes(mode), 'Choose a draft smoke mode');
assert.ok(stateFile, 'A private gate scratch state file is required');
requireVerificationProject(project);
const adminEmail = process.env.STARTRACK_BOOTSTRAP_ADMIN_EMAIL;
const password = process.env.STARTRACK_BOOTSTRAP_ADMIN_PASSWORD;
assert.ok(adminEmail && password, 'Synthetic gate credentials are required');
assert.equal(adminEmail, 'admin@startrack.test', 'Only synthetic gate accounts are permitted');

function docker(args) {
  return execFileSync('docker', args, { encoding: 'utf8', timeout: 15000,
    stdio: ['ignore', 'pipe', 'pipe'] }).trim();
}

const ids = docker(['ps', '--filter', `label=com.docker.compose.project=${project}`,
  '--filter', 'label=com.docker.compose.service=backend', '--format', '{{.ID}}']).split('\n').filter(Boolean);
assert.equal(ids.length, 1, 'Exactly one running isolated verification backend is required');
const container = JSON.parse(docker(['inspect', ids[0]]))[0];
assert.equal(container.Config.Labels['com.docker.compose.project'], project);
assert.equal(container.Config.Labels['com.docker.compose.service'], 'backend');
const ports = container.NetworkSettings.Ports['8080/tcp'];
assert.equal(ports?.length, 1, 'One isolated backend port binding is required');
assert.equal(ports[0].HostIp, '127.0.0.1', 'Verification must use a loopback backend');
assert.match(ports[0].HostPort, /^\d+$/);
const base = `http://127.0.0.1:${ports[0].HostPort}`;
if (process.env.STARTRACK_API_URL) {
  assert.equal(process.env.STARTRACK_API_URL.replace(/\/$/, ''), base,
    'Supplied API URL must match the verified isolated backend');
}

async function request(path, { token, method = 'GET', data, headers = {}, expected = 200 } = {}) {
  const response = await fetch(base + path, {
    method,
    headers: { 'content-type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...headers },
    ...(data === undefined ? {} : { body: JSON.stringify(data) }),
    signal: AbortSignal.timeout(15000),
  });
  assert.equal(response.status, expected, `${method} ${path} returned an unexpected HTTP status`);
  if (expected >= 400 || expected === 204) return undefined;
  const text = await response.text();
  return text ? JSON.parse(text) : undefined;
}

async function signIn(email) {
  const result = await request('/api/auth/signin', { method: 'POST', data: { email, password } });
  assert.equal(typeof result.accessToken, 'string', 'Sign-in must return a token');
  return result.accessToken;
}

function payload(projectName) {
  return { projectName, groupMemberRows: [], subContractorsRows: [], ppiRows: [], outputRows: [],
    collaborationRows: [], externalAdvisorsRows: [], fundingRows: [], fundingOverviewRows: [], otrRows: [] };
}

function complete(projectName) {
  return { ...payload(projectName), firstNamePI: 'Synthetic', lastNamePI: 'Researcher',
    emailPI: 'researcher@startrack.test', departmentPI: 'Synthetic Research', crsidPI: 'test123',
    modality: ['Diagnostic'], areaOfExpertise: ['Cancer'],
    collaborationRows: [{ collaboration: 'None' }],
    fundingOverviewRows: [{ fundingOverview: ['UKRI'], schemeOverview: 'MRC DPFS' }] };
}

function outputs() {
  return [
    { outputType: 'academic-publication', output: 'Academic publication', title: 'Synthetic first publication', reference: '10.1234/first', outputQuantity: 1, outputDate: '2026-10-02' },
    { outputType: 'academic-publication', output: 'Academic publication', title: 'Synthetic second publication', reference: '10.1234/second', outputQuantity: 1 },
    { output: 'Historical publication summary', outputQuantity: 2, output_description: 'Recorded aggregate without individual references' },
    { outputType: 'commercial-investment', output: 'Commercialisation investment', title: 'Synthetic investment', amount: '99999999999999999.99', currency: 'GBP' },
  ];
}

function assertOutputs(rows) {
  const publications = rows.filter(row => row.outputType === 'academic-publication');
  assert.equal(publications.length, 2, 'Two individual publications must remain separate');
  assert.equal(publications.reduce((total, row) => total + row.outputQuantity, 0), 2);
  assert.deepEqual(publications.map(row => row.reference).sort(), ['10.1234/first', '10.1234/second']);
  assert.equal(rows.find(row => row.reference === '10.1234/first').outputDate, '2026-10-02');
  assert.equal(rows.find(row => row.outputType === 'commercial-investment').amount, '99999999999999999.99');
  assert.equal(rows.filter(row => !row.outputType).length, 1, 'The historical aggregate must not become invented publications');
  assert.equal(rows.find(row => !row.outputType).outputQuantity, 2);
}

function personnel() {
  const base = { involvementType: 'personnel', otrTeamMember: 'Synthetic Member', roles: ['project-manager', 'regulatory-adviser'], currency: 'GBP', fte: '0.20', involvementStartDate: '2027-08-01', involvementEndDate: '2029-07-31' };
  return [{ ...base, fundingSource: 'project-grant', fundingReference: 'Project award', allocatedAmount: '99999999999999999.99' },
    { ...base, fundingSource: 'otr-internal', fundingReference: 'OTR award', allocatedAmount: '0.10', involvementStartDate: '2029-08-01', involvementEndDate: '2030-01-31' },
    { otrTeamMember: 'Legacy member', otrRole: 'Original mixed role', otrFunding: 'Original support notes', otrDate: '2026-01-02T03:04:05.123Z' }];
}

function assertPersonnel(rows) {
  const typed = rows.filter(row => row.involvementType === 'personnel');
  assert.equal(typed.length, 2, 'Same-person funding arrangements must remain separate');
  assert.deepEqual(typed.map(row => row.otrTeamMember), ['Synthetic Member', 'Synthetic Member']);
  assert.deepEqual(typed.map(row => row.fundingSource).sort(), ['otr-internal', 'project-grant']);
  const project = typed.find(row => row.fundingSource === 'project-grant');
  assert.equal(project.allocatedAmount, '99999999999999999.99');
  assert.equal(project.fte, '0.20');
  assert.deepEqual(project.roles, ['project-manager', 'regulatory-adviser']);
  assert.equal(project.involvementStartDate, '2027-08-01');
  assert.equal(project.involvementEndDate, '2029-07-31');
  const legacy = rows.find(row => !row.involvementType);
  assert.equal(legacy.otrRole, 'Original mixed role');
  assert.equal(legacy.otrFunding, 'Original support notes');
  assert.equal(new Date(legacy.otrDate).getTime(), new Date('2026-01-02T03:04:05.123Z').getTime());
  assert.equal(legacy.allocatedAmount, null);
}

const ownerEmail = `draft-${project.slice('startrack_verify_'.length)}@startrack.test`;
const path = '/api/project-drafts';

async function assertPrivateDraft(token, draft, name) {
  const loaded = await request(`${path}/${draft.id}`, { token });
  assert.equal(loaded.revision, draft.revision, 'The exact saved draft revision must survive');
  assert.equal(loaded.data.projectName, name, 'The exact saved draft name must survive');
  const mine = await request(path, { token });
  assert.ok(mine.some(row => row.id === draft.id && row.revision === draft.revision));
  for (const route of ['/api/projects', '/projectCreate/allData', '/projectCreate/allDatalatest']) {
    const published = await request(route, { token });
    assert.ok(!published.some(row => row.projectName === name), 'Private draft must not leak into project listings');
  }
}

if (mode === 'after-restart') {
  const state = JSON.parse(readFileSync(stateFile, 'utf8'));
  assert.equal(state.project, project);
  assert.equal(state.ownerEmail, ownerEmail);
  assert.equal(typeof state.id, 'string');
  assert.ok(Number.isSafeInteger(state.revision) && state.revision > 0);
  const owner = await signIn(ownerEmail);
  await assertPrivateDraft(owner, state, state.name);
  const loaded = await request(`${path}/${state.id}`, { token: owner });
  assert.deepEqual(loaded.data, state.data, 'The full saved draft payload must survive restart');
  console.log(JSON.stringify({ draftRestartPersistence: 'pass', recreatedRecords: 0 }));
} else {
  const admin = await signIn(adminEmail);
  await request('/api/auth/signup', { method: 'POST', data: { firstName: 'Draft', lastName: 'Tester',
    email: ownerEmail, password, matchingPassword: password } });
  await request(`/sybeUser/activate/${encodeURIComponent(ownerEmail)}`, { token: admin, method: 'PUT' });
  const owner = await signIn(ownerEmail);
  const name = `Synthetic private draft ${randomUUID()}`;
  const data = { ...payload(name), outputRows: outputs(), otrRows: personnel() };
  const creationId = randomUUID();
  const headers = { 'Idempotency-Key': creationId };
  const draft = await request(path, { token: owner, method: 'POST', headers, data, expected: 201 });
  const repeated = await request(path, { token: owner, method: 'POST', headers, data, expected: 201 });
  assert.equal(repeated.id, draft.id, 'Creation retry must return the same draft');
  assert.equal(repeated.revision, draft.revision);
  assert.equal((await request(path, { token: owner })).filter(row => row.id === draft.id).length, 1);
  await assertPrivateDraft(owner, draft, name);
  assertOutputs((await request(`${path}/${draft.id}`, { token: owner })).data.outputRows);
  assertPersonnel((await request(`${path}/${draft.id}`, { token: owner })).data.otrRows);
  assert.ok(!(await request(path, { token: admin })).some(row => row.id === draft.id));
  const update = { expectedRevision: draft.revision, data };
  const publish = { ...update, operationId: randomUUID() };
  await request(`${path}/${draft.id}`, { token: admin, expected: 404 });
  await request(`${path}/${draft.id}`, { token: admin, method: 'PUT', data: update, expected: 404 });
  await request(`${path}/${draft.id}/publish`, { token: admin, method: 'POST', data: publish, expected: 404 });
  for (const [route, method, body] of [[path, 'GET'], [`${path}/${draft.id}`, 'GET'],
    [path, 'POST', data], [`${path}/${draft.id}`, 'PUT', update], [`${path}/${draft.id}/publish`, 'POST', publish]]) {
    await request(route, { method, data: body, headers, expected: 401 });
  }
  for (const bad of [{ ...data, emailPI: 'a..b@example.org' },
    { ...data, fundingOverviewRows: [{ fundingOverviewStartDate: '2026-02-30' }] },
    { ...data, otrRows: [{ ...personnel()[0], fte: '1.01' }] },
    { ...data, otrRows: [{ ...personnel()[0], allocatedAmount: '-0.01' }] },
    { ...data, otrRows: [{ ...personnel()[0], involvementEndDate: '2027-01-01' }] },
    { ...data, otrRows: [{ ...personnel()[0], involvementStartDate: '2027-02-30' }] }]) {
    await request(path, { token: owner, method: 'POST', headers: { 'Idempotency-Key': randomUUID() }, data: bad, expected: 400 });
    await request(`${path}/${draft.id}`, { token: owner, method: 'PUT',
      data: { expectedRevision: draft.revision, data: bad }, expected: 400 });
  }
  await request(`${path}/${draft.id}/publish`, { token: owner, method: 'POST', data: publish, expected: 400 });
  const changed = await request(`${path}/${draft.id}`, { token: owner, method: 'PUT',
    data: { expectedRevision: draft.revision, data: { ...data, briefDescription: 'Synthetic saved edit' } } });
  assert.equal(changed.revision, draft.revision + 1);
  await request(`${path}/${draft.id}`, { token: owner, method: 'PUT', data: update, expected: 409 });
  const publishedName = `Synthetic published draft ${randomUUID()}`;
  const publication = { expectedRevision: changed.revision, operationId: randomUUID(), data: { ...complete(publishedName), outputRows: outputs(), otrRows: personnel() } };
  const result = await request(`${path}/${draft.id}/publish`, { token: owner, method: 'POST', data: publication });
  const replay = await request(`${path}/${draft.id}/publish`, { token: owner, method: 'POST', data: publication });
  assert.equal(replay.projectId, result.projectId);
  const published = await request('/api/projects', { token: owner });
  assert.equal(published.filter(row => row.projectName === publishedName).length, 1);
  const original = await request(`/api/projects/${result.projectId}`, { token: owner });
  assertOutputs(original.outputRows);
  assertPersonnel(original.otrRows);
  const projectedOtr = await request(`/projectCreate/allOTR/${original.id}`, { token: owner });
  assertPersonnel(projectedOtr);
  const edited = await request(`/api/projects/${result.projectId}/versions`, { token: owner, method: 'POST', expected: 201,
    data: { ...publication.data, expectedVersion: original.versionNumber, otrRows: personnel().map(row => row.fundingSource === 'otr-internal' ? { ...row, fundingReference: 'Revised OTR award' } : row), outputRows: outputs().map(row => row.reference === '10.1234/second' ? { ...row, title: 'Synthetic edited publication' } : row) } });
  assertOutputs(edited.outputRows);
  assertPersonnel(edited.otrRows);
  assert.equal(edited.otrRows.find(row => row.fundingSource === 'otr-internal').fundingReference, 'Revised OTR award');
  const history = await request(`/api/projects/${result.projectId}/versions`, { token: owner });
  assert.equal(history.length, 2);
  assert.equal(history.find(version => version.versionNumber === 1).outputRows.find(row => row.reference === '10.1234/second').title, 'Synthetic second publication');
  assert.equal(history.find(version => version.versionNumber === 1).otrRows.find(row => row.fundingSource === 'otr-internal').fundingReference, 'OTR award');
  await request(`${path}/${draft.id}/publish`, { token: owner, method: 'POST',
    data: { ...publication, operationId: randomUUID() }, expected: 409 });
  await request(`${path}/${draft.id}`, { token: owner, method: 'PUT',
    data: { expectedRevision: changed.revision + 1, data }, expected: 409 });
  const persistentName = `Synthetic restart draft ${randomUUID()}`;
  const persistent = await request(path, { token: owner, method: 'POST',
    headers: { 'Idempotency-Key': randomUUID() }, data: { ...payload(persistentName), outputRows: outputs(), otrRows: personnel() }, expected: 201 });
  await assertPrivateDraft(owner, persistent, persistentName);
  writeFileSync(stateFile, JSON.stringify({ project, ownerEmail, id: persistent.id,
    revision: persistent.revision, name: persistentName, data: persistent.data }), { flag: 'wx', mode: 0o600 });
  console.log(JSON.stringify({ draftPrivacy: 'pass', draftValidation: 'pass', draftConflicts: 'pass',
    draftCreationRetry: 'pass', draftPublicationRetry: 'pass', restartDraftPrepared: 'pass' }));
}
