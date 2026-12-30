import { readFileSync } from 'node:fs';
import { before, beforeEach, after, test } from 'node:test';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, deleteDoc } from 'firebase/firestore';

const PROJECT = 'demo-cheong-rules';
let env;

function authed(uid, token) {
  return env.authenticatedContext(uid, token).firestore();
}

async function seed() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users/owner1'), { role: 'owner', status: 'active', storeIds: ['store-a', 'store-b'], displayName: '점주' });
    await setDoc(doc(db, 'users/mgr1'), { role: 'manager', status: 'active', storeIds: ['store-a'], displayName: '매니저' });
    await setDoc(doc(db, 'users/staff1'), { role: 'staff', status: 'active', storeIds: ['store-a'], displayName: '직원A' });
    await setDoc(doc(db, 'users/staff2'), { role: 'staff', status: 'suspended', storeIds: ['store-a'], displayName: '정지직원' });
    await setDoc(doc(db, 'users/staff3'), { role: 'staff', status: 'removed', storeIds: ['store-a'], displayName: '퇴사직원' });
    await setDoc(doc(db, 'stores/store-a'), { name: '가상A점' });
    await setDoc(doc(db, 'stores/store-a/ledger/l1'), { storeId: 'store-a', month: '2026-12', kind: 'cost', category: 'labor', amount: 1000, deleted: false, version: 1 });
    await setDoc(doc(db, 'stores/store-a/notices/n1'), { storeId: 'store-a', title: '공지', deleted: false, pinned: true });
    await setDoc(doc(db, 'stores/store-b/notices/n2'), { storeId: 'store-b', title: '다른매장', deleted: false });
    await setDoc(doc(db, 'pushTokens/staff1_phone'), { uid: 'staff1', role: 'staff', token: 'fake' });
  });
}

const ownerTok = { role: 'owner', stores: ['store-a', 'store-b'] };
const mgrTok = { role: 'manager', stores: ['store-a'] };
const staffTok = { role: 'staff', stores: ['store-a'] };

before(async () => {
  env = await initializeTestEnvironment({
    projectId: PROJECT,
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});

beforeEach(async () => {
  await env.clearFirestore();
  await seed();
});

after(async () => {
  await env.cleanup();
});

test('owner can read ledger, manager and staff cannot', async () => {
  await assertSucceeds(getDoc(doc(authed('owner1', ownerTok), 'stores/store-a/ledger/l1')));
  await assertFails(getDoc(doc(authed('mgr1', mgrTok), 'stores/store-a/ledger/l1')));
  await assertFails(getDoc(doc(authed('staff1', staffTok), 'stores/store-a/ledger/l1')));
});

test('manager can write notices and inventory for assigned store only', async () => {
  await assertSucceeds(setDoc(doc(authed('mgr1', mgrTok), 'stores/store-a/notices/n3'), { storeId: 'store-a', title: '매니저 공지', deleted: false }));
  await assertFails(setDoc(doc(authed('mgr1', mgrTok), 'stores/store-b/notices/n4'), { storeId: 'store-b', title: '다른매장', deleted: false }));
  await assertSucceeds(setDoc(doc(authed('mgr1', mgrTok), 'stores/store-a/inventory/milk'), { storeId: 'store-a', quantity: 3 }));
  await assertFails(setDoc(doc(authed('mgr1', mgrTok), 'stores/store-a/settlements/s1'), { amount: 1 }));
});

test('staff cannot read another store notice', async () => {
  await assertSucceeds(getDoc(doc(authed('staff1', staffTok), 'stores/store-a/notices/n1')));
  await assertFails(getDoc(doc(authed('staff1', staffTok), 'stores/store-b/notices/n2')));
});

test('suspended and removed staff are locked out immediately', async () => {
  await assertFails(getDoc(doc(authed('staff2', staffTok), 'stores/store-a/notices/n1')));
  await assertFails(getDoc(doc(authed('staff3', staffTok), 'stores/store-a/notices/n1')));
});

test('client cannot change own role', async () => {
  await assertFails(updateDoc(doc(authed('staff1', staffTok), 'users/staff1'), { role: 'owner' }));
});

test('ledger soft delete only, hard delete denied', async () => {
  const db = authed('owner1', ownerTok);
  await assertSucceeds(updateDoc(doc(db, 'stores/store-a/ledger/l1'), {
    deleted: true, deletedAt: '2026-12-30T00:00:00Z', deletedBy: 'owner1', version: 2, updatedAt: '2026-12-30T00:00:00Z',
  }));
  await assertFails(deleteDoc(doc(db, 'stores/store-a/ledger/l1')));
});

test('ledger audit is append only', async () => {
  const db = authed('owner1', ownerTok);
  await assertSucceeds(setDoc(doc(db, 'stores/store-a/ledgerAudit/a1'), {
    actorUid: 'owner1', at: '2026-12-30T00:00:00Z', before: { amount: 1000 }, after: { amount: 1200 }, entryId: 'l1',
  }));
  await assertFails(updateDoc(doc(db, 'stores/store-a/ledgerAudit/a1'), { after: { amount: 1 } }));
});

test('owner or manager can delete a removed staff push token', async () => {
  await assertSucceeds(deleteDoc(doc(authed('owner1', ownerTok), 'pushTokens/staff1_phone')));
});

test('staff can request a shift swap for own store', async () => {
  await assertSucceeds(setDoc(doc(authed('staff1', staffTok), 'stores/store-a/shiftSwaps/sw1'), {
    requesterUid: 'staff1', status: 'requested', shiftId: 'sh1',
  }));
});
