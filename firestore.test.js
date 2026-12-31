const { test, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'gen-lang-client-0718525585';
const DATABASE_ID = 'ai-studio-android-swiftdro-c2e3ed50-031a-4fd5-9669-87beb93d9d4a';
const ADMIN_EMAIL = 'lealemsisay6@gmail.com';

let testEnv;

const past = () => new Date(Date.now() - 1000);
const future = () => new Date(Date.now() + 60_000);

function validUser(uid, role = 'CUSTOMER') {
  return {
    uid,
    email: `${uid}@example.com`,
    displayName: 'Test User',
    role,
    createdAt: past(),
    updatedAt: past(),
  };
}

function validOrder(uid, overrides = {}) {
  return {
    userId: uid,
    orderNumber: 'SD-1042',
    orderType: 'FOOD',
    vendorId: 'habesha-hearth',
    title: 'Habesha Hearth',
    subtitle: '2 items · Food delivery',
    itemsSummary: '2× Doro Wat Bowl',
    status: 'CONFIRMED',
    statusStep: 0,
    pickupLabel: 'Habesha Hearth',
    dropoffAddress: 'Home · 742 Cedar Grove Ave',
    dropoffInstructions: 'Leave at lobby',
    courierName: 'Dawit B.',
    courierVehicle: 'Electric Scooter · EV-402',
    subtotalCents: 2800,
    deliveryFeeCents: 199,
    serviceFeeCents: 140,
    discountCents: 0,
    tipCents: 200,
    totalCents: 3339,
    etaMinutes: 25,
    userRating: 0,
    createdAt: past(),
    updatedAt: past(),
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync('firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules,
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

test('Unauthenticated users are denied read and write on all user collections', async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection('users').doc('alice').get());
  await assertFails(unauth.collection('orders').doc('ord1').set(validOrder('alice')));
  await assertFails(unauth.collection('addresses').doc('addr1').get());
  await assertFails(unauth.collection('favorites').doc('alice_habesha-hearth').get());
});

test('User can create own CUSTOMER profile but cannot self-assign ADMINISTRATOR or change role', async () => {
  const alice = testEnv.authenticatedContext('alice', { email: 'alice@example.com', email_verified: true }).firestore();

  // Allowed create with CUSTOMER
  await assertSucceeds(alice.collection('users').doc('alice').set(validUser('alice', 'CUSTOMER')));

  // Denied self-assigning ADMINISTRATOR on create
  const bob = testEnv.authenticatedContext('bob', { email: 'bob@example.com', email_verified: true }).firestore();
  await assertFails(bob.collection('users').doc('bob').set(validUser('bob', 'ADMINISTRATOR')));

  // Denied escalating role on update
  await assertFails(
    alice.collection('users').doc('alice').update({ role: 'ADMINISTRATOR', updatedAt: past() }),
  );

  // Allowed updating displayName
  await assertSucceeds(
    alice.collection('users').doc('alice').update({ displayName: 'Alice M.', updatedAt: past() }),
  );
});

test('Users cannot read or modify another user profile, address, order, or favorite', async () => {
  const alice = testEnv.authenticatedContext('alice', { email: 'alice@example.com' }).firestore();
  const bob = testEnv.authenticatedContext('bob', { email: 'bob@example.com' }).firestore();

  await assertSucceeds(alice.collection('users').doc('alice').set(validUser('alice')));
  await assertFails(bob.collection('users').doc('alice').get());

  await assertSucceeds(
    alice.collection('addresses').doc('addr_1').set({
      userId: 'alice',
      label: 'Home',
      street: '742 Cedar Grove Ave',
      instructions: 'Gate code 1234',
      defaultAddress: true,
      createdAt: past(),
      updatedAt: past(),
    }),
  );
  await assertFails(bob.collection('addresses').doc('addr_1').get());
  await assertFails(bob.collection('addresses').doc('addr_1').delete());

  await assertSucceeds(alice.collection('orders').doc('ord_1').set(validOrder('alice')));
  await assertFails(bob.collection('orders').doc('ord_1').get());
  await assertFails(
    bob.collection('orders').doc('ord_1').update({ status: 'CANCELLED', updatedAt: past() }),
  );
});

test('Filtered list queries succeed for owner and unfiltered list queries fail for non-admin', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  await assertSucceeds(alice.collection('orders').doc('ord_a').set(validOrder('alice')));
  await assertSucceeds(alice.collection('orders').where('userId', '==', 'alice').get());
  await assertFails(alice.collection('orders').get());
});

test('Future timestamp and spoofed unverified admin email are rejected', async () => {
  const spoofAdmin = testEnv.authenticatedContext('spoof', {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofAdmin.collection('orders').get());

  const realAdmin = testEnv.authenticatedContext('admin_uid', {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(realAdmin.collection('orders').get());

  const alice = testEnv.authenticatedContext('alice').firestore();
  await assertFails(alice.collection('orders').doc('ord_future').set(validOrder('alice', { createdAt: future() })));
});

test('Favorites enforce deterministic ID {userId}_{vendorId} to prevent duplicates', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  await assertSucceeds(
    alice.collection('favorites').doc('alice_habesha-hearth').set({
      userId: 'alice',
      vendorId: 'habesha-hearth',
      createdAt: past(),
    }),
  );
  await assertFails(
    alice.collection('favorites').doc('random_dup_id').set({
      userId: 'alice',
      vendorId: 'habesha-hearth',
      createdAt: past(),
    }),
  );
});

test('Clients cannot write admins collection or forge notifications', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  await assertFails(alice.collection('admins').doc('alice').set({ grantedAt: past() }));
  await assertFails(
    alice.collection('notifications').doc('n1').set({
      userId: 'alice',
      title: 'Fake Promo',
      body: 'Free food',
      read: false,
      createdAt: past(),
      updatedAt: past(),
    }),
  );
});

test('UserMedia allows owner compressed JPEG upload and blocks cross-user or invalid uploads', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  const bob = testEnv.authenticatedContext('bob').firestore();
  const validUri = 'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD=';

  // Owner upload succeeds
  await assertSucceeds(
    alice.collection('userMedia').doc('alice').set({
      userId: 'alice',
      contentType: 'image/jpeg',
      sizeBytes: 1024,
      dataUri: validUri,
      updatedAt: past(),
    }),
  );

  // Owner read succeeds; cross-user read/write denied
  await assertSucceeds(alice.collection('userMedia').doc('alice').get());
  await assertFails(bob.collection('userMedia').doc('alice').get());
  await assertFails(
    bob.collection('userMedia').doc('alice').set({
      userId: 'alice',
      contentType: 'image/jpeg',
      sizeBytes: 1024,
      dataUri: validUri,
      updatedAt: past(),
    }),
  );

  // Invalid content type or oversized payload rejected
  await assertFails(
    alice.collection('userMedia').doc('alice').set({
      userId: 'alice',
      contentType: 'image/svg+xml',
      sizeBytes: 1024,
      dataUri: validUri,
      updatedAt: past(),
    }),
  );
  await assertFails(
    alice.collection('userMedia').doc('alice').set({
      userId: 'alice',
      contentType: 'image/jpeg',
      sizeBytes: 500000,
      dataUri: validUri,
      updatedAt: past(),
    }),
  );

  // Owner delete succeeds
  await assertSucceeds(alice.collection('userMedia').doc('alice').delete());
});

test('Restaurant owner can manage only owned restaurant, menu items, media, and incoming orders', async () => {
  const admin = testEnv.authenticatedContext('admin_uid', {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ownerA = testEnv.authenticatedContext('owner_a').firestore();
  const ownerB = testEnv.authenticatedContext('owner_b').firestore();
  const customer = testEnv.authenticatedContext('cust_1').firestore();

  // Admin creates restaurant owned by owner_a
  await assertSucceeds(
    admin.collection('restaurants').doc('rest_a').set({
      ownerId: 'owner_a',
      name: 'Habesha Kitchen',
      category: 'Traditional',
      tagline: 'Fresh injera & wats',
      rating: 4.8,
      etaMinutes: 25,
      deliveryFeeCents: 199,
      open: true,
      createdAt: past(),
      updatedAt: past(),
    }),
  );

  // owner_a can update allowed profile fields, but not ownerId or rating
  await assertSucceeds(
    ownerA.collection('restaurants').doc('rest_a').update({
      tagline: 'Authentic Addis flavors',
      open: false,
      updatedAt: past(),
    }),
  );
  await assertFails(
    ownerA.collection('restaurants').doc('rest_a').update({ rating: 5.0, updatedAt: past() }),
  );
  await assertFails(
    ownerA.collection('restaurants').doc('rest_a').update({ ownerId: 'owner_b', updatedAt: past() }),
  );

  // owner_b and customer cannot update rest_a
  await assertFails(
    ownerB.collection('restaurants').doc('rest_a').update({ open: true, updatedAt: past() }),
  );
  await assertFails(
    customer.collection('restaurants').doc('rest_a').update({ open: true, updatedAt: past() }),
  );

  // owner_a can create, update, and upload free media for menu item under rest_a
  await assertSucceeds(
    ownerA.collection('menuItems').doc('item_1').set({
      restaurantId: 'rest_a',
      ownerId: 'owner_a',
      name: 'Doro Wat',
      description: 'Slow-simmered spicy chicken stew',
      priceCents: 1650,
      available: true,
      createdAt: past(),
      updatedAt: past(),
    }),
  );
  await assertFails(
    ownerB.collection('menuItems').doc('item_2').set({
      restaurantId: 'rest_a',
      ownerId: 'owner_b',
      name: 'Spoof Dish',
      description: 'Unauthorized item',
      priceCents: 500,
      available: true,
      createdAt: past(),
      updatedAt: past(),
    }),
  );

  const validUri = 'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD=';
  await assertSucceeds(
    ownerA.collection('menuItemMedia').doc('item_1').set({
      menuItemId: 'item_1',
      restaurantId: 'rest_a',
      ownerId: 'owner_a',
      contentType: 'image/jpeg',
      sizeBytes: 2048,
      dataUri: validUri,
      updatedAt: past(),
    }),
  );
  await assertFails(
    ownerB.collection('menuItemMedia').doc('item_1').set({
      menuItemId: 'item_1',
      restaurantId: 'rest_a',
      ownerId: 'owner_b',
      contentType: 'image/jpeg',
      sizeBytes: 2048,
      dataUri: validUri,
      updatedAt: past(),
    }),
  );

  // Customer creates order referencing rest_a and verified restaurantOwnerId
  await assertSucceeds(
    customer.collection('orders').doc('ord_rest_1').set(
      validOrder('cust_1', { vendorId: 'rest_a', restaurantOwnerId: 'owner_a' }),
    ),
  );
  // Spoofed restaurantOwnerId is rejected
  await assertFails(
    customer.collection('orders').doc('ord_spoof').set(
      validOrder('cust_1', { vendorId: 'rest_a', restaurantOwnerId: 'owner_b' }),
    ),
  );

  // owner_a can list own incoming orders and update status/step/eta only
  await assertSucceeds(
    ownerA.collection('orders').where('restaurantOwnerId', '==', 'owner_a').get(),
  );
  await assertSucceeds(
    ownerA.collection('orders').doc('ord_rest_1').update({
      status: 'PREPARING',
      statusStep: 1,
      etaMinutes: 20,
      updatedAt: past(),
    }),
  );
  // owner_a cannot alter order total
  await assertFails(
    ownerA.collection('orders').doc('ord_rest_1').update({
      totalCents: 99999,
      updatedAt: past(),
    }),
  );
  // owner_b cannot read or update owner_a's order
  await assertFails(ownerB.collection('orders').doc('ord_rest_1').get());
  await assertFails(
    ownerB.collection('orders').doc('ord_rest_1').update({
      status: 'CANCELLED',
      updatedAt: past(),
    }),
  );
});

test('Delivery rider can update only assigned orders with valid stage transitions and manage own availability', async () => {
  const admin = testEnv.authenticatedContext('admin_uid', {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const riderA = testEnv.authenticatedContext('rider_a').firestore();
  const riderB = testEnv.authenticatedContext('rider_b').firestore();
  const customer = testEnv.authenticatedContext('cust_2').firestore();

  // Users sign up as CUSTOMER first, then admin promotes rider_a and rider_b
  await assertSucceeds(riderA.collection('users').doc('rider_a').set(validUser('rider_a', 'CUSTOMER')));
  await assertSucceeds(riderB.collection('users').doc('rider_b').set(validUser('rider_b', 'CUSTOMER')));
  await assertSucceeds(customer.collection('users').doc('cust_2').set(validUser('cust_2', 'CUSTOMER')));
  await assertSucceeds(admin.collection('users').doc('rider_a').update({ role: 'DELIVERY_RIDER', updatedAt: past() }));
  await assertSucceeds(admin.collection('users').doc('rider_b').update({ role: 'DELIVERY_RIDER', updatedAt: past() }));

  // Rider availability profile: own allowed, cross-rider & customer denied
  await assertSucceeds(
    riderA.collection('riderProfiles').doc('rider_a').set({
      userId: 'rider_a',
      available: true,
      vehicleLabel: 'Bajaj / Scooter · AA-402',
      updatedAt: past(),
    }),
  );
  await assertFails(riderB.collection('riderProfiles').doc('rider_a').get());
  await assertFails(
    customer.collection('riderProfiles').doc('cust_2').set({
      userId: 'cust_2',
      available: true,
      updatedAt: past(),
    }),
  );

  // Customer creates order, admin assigns it to rider_a
  await assertSucceeds(
    customer.collection('orders').doc('ord_del_1').set(validOrder('cust_2')),
  );
  await assertSucceeds(
    admin.collection('orders').doc('ord_del_1').update({
      riderId: 'rider_a',
      riderStage: 'ASSIGNED',
      updatedAt: past(),
    }),
  );

  // Rider cannot self-assign an unassigned order
  await assertSucceeds(
    customer.collection('orders').doc('ord_unassigned').set(validOrder('cust_2')),
  );
  await assertFails(
    riderA.collection('orders').doc('ord_unassigned').update({
      riderId: 'rider_a',
      updatedAt: past(),
    }),
  );

  // rider_b cannot read or modify rider_a's assigned order
  await assertFails(riderB.collection('orders').doc('ord_del_1').get());
  await assertFails(
    riderB.collection('orders').doc('ord_del_1').update({
      riderStage: 'ACCEPTED',
      updatedAt: past(),
    }),
  );

  // rider_a can query own assigned orders
  await assertSucceeds(
    riderA.collection('orders').where('riderId', '==', 'rider_a').get(),
  );

  // rider_a cannot jump straight from ASSIGNED to DELIVERED
  await assertFails(
    riderA.collection('orders').doc('ord_del_1').update({
      riderStage: 'DELIVERED',
      status: 'DELIVERED',
      statusStep: 3,
      updatedAt: past(),
    }),
  );

  // rider_a cannot modify order total
  await assertFails(
    riderA.collection('orders').doc('ord_del_1').update({
      totalCents: 1,
      updatedAt: past(),
    }),
  );

  // Valid sequential workflow: ASSIGNED -> ACCEPTED -> ARRIVED_AT_RESTAURANT -> PICKED_UP -> ON_THE_WAY -> DELIVERED
  await assertSucceeds(
    riderA.collection('orders').doc('ord_del_1').update({
      riderStage: 'ACCEPTED',
      etaMinutes: 22,
      updatedAt: past(),
    }),
  );
  await assertSucceeds(
    riderA.collection('orders').doc('ord_del_1').update({
      riderStage: 'ARRIVED_AT_RESTAURANT',
      updatedAt: past(),
    }),
  );
  await assertSucceeds(
    riderA.collection('orders').doc('ord_del_1').update({
      riderStage: 'PICKED_UP',
      status: 'PICKED_UP',
      statusStep: 2,
      etaMinutes: 14,
      updatedAt: past(),
    }),
  );
  await assertSucceeds(
    riderA.collection('orders').doc('ord_del_1').update({
      riderStage: 'ON_THE_WAY',
      status: 'PICKED_UP',
      statusStep: 2,
      etaMinutes: 8,
      updatedAt: past(),
    }),
  );
  await assertSucceeds(
    riderA.collection('orders').doc('ord_del_1').update({
      riderStage: 'DELIVERED',
      status: 'DELIVERED',
      statusStep: 3,
      etaMinutes: 0,
      updatedAt: past(),
    }),
  );

  // Cannot mutate after DELIVERED
  await assertFails(
    riderA.collection('orders').doc('ord_del_1').update({
      etaMinutes: 10,
      updatedAt: past(),
    }),
  );
});

test('Administrator protects admin accounts, suspends non-admin users/restaurants, reviews applications, and writes immutable audit logs', async () => {
  const admin = testEnv.authenticatedContext('admin_uid', {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext('alice').firestore();
  const owner = testEnv.authenticatedContext('owner_x').firestore();

  // Seed users via normal CUSTOMER signup + admin profile doc
  await assertSucceeds(alice.collection('users').doc('alice').set(validUser('alice', 'CUSTOMER')));
  await assertSucceeds(owner.collection('users').doc('owner_x').set(validUser('owner_x', 'CUSTOMER')));
  await assertSucceeds(admin.collection('users').doc('admin_uid').set(validUser('admin_uid', 'CUSTOMER')));

  // Admin cannot self-promote to ADMINISTRATOR or promote anyone else to ADMINISTRATOR via client
  await assertFails(admin.collection('users').doc('admin_uid').update({ role: 'ADMINISTRATOR', updatedAt: past() }));
  await assertFails(admin.collection('users').doc('admin_uid').update({ accountStatus: 'SUSPENDED', updatedAt: past() }));
  await assertFails(admin.collection('users').doc('alice').update({ role: 'ADMINISTRATOR', updatedAt: past() }));

  // Admin can suspend and reactivate a non-admin account; user cannot reactivate self
  await assertSucceeds(admin.collection('users').doc('alice').update({ accountStatus: 'SUSPENDED', updatedAt: past() }));
  await assertFails(alice.collection('users').doc('alice').update({ accountStatus: 'ACTIVE', updatedAt: past() }));
  await assertSucceeds(admin.collection('users').doc('alice').update({ accountStatus: 'ACTIVE', updatedAt: past() }));

  // Seed an actual ADMINISTRATOR user document via rules-disabled admin context and confirm client admin cannot modify it
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('users').doc('other_admin').set(validUser('other_admin', 'ADMINISTRATOR'));
  });
  await assertFails(admin.collection('users').doc('other_admin').update({ accountStatus: 'SUSPENDED', updatedAt: past() }));
  await assertFails(admin.collection('users').doc('other_admin').update({ role: 'CUSTOMER', updatedAt: past() }));
  await assertFails(admin.collection('users').doc('other_admin').delete());

  // Restaurant suspension blocks owner from reopening
  await assertSucceeds(
    admin.collection('restaurants').doc('rest_x').set({
      ownerId: 'owner_x',
      name: 'Bole Cafe',
      category: 'Coffee',
      tagline: 'Roasted Ethiopian beans',
      rating: 4.9,
      etaMinutes: 20,
      deliveryFeeCents: 2500,
      open: true,
      createdAt: past(),
      updatedAt: past(),
    }),
  );
  // Cannot suspend while keeping open = true
  await assertFails(admin.collection('restaurants').doc('rest_x').update({ suspended: true, open: true, updatedAt: past() }));
  await assertSucceeds(admin.collection('restaurants').doc('rest_x').update({ suspended: true, open: false, updatedAt: past() }));
  await assertFails(owner.collection('restaurants').doc('rest_x').update({ open: true, updatedAt: past() }));
  await assertFails(owner.collection('restaurants').doc('rest_x').update({ suspended: false, updatedAt: past() }));
  await assertSucceeds(admin.collection('restaurants').doc('rest_x').update({ suspended: false, open: true, updatedAt: past() }));

  // Restaurant application workflow: applicant creates PENDING, only admin approves/rejects
  await assertSucceeds(
    owner.collection('restaurantApplications').doc('app_rest_1').set({
      userId: 'owner_x',
      restaurantName: 'Addis Spice House',
      category: 'Traditional',
      tagline: 'Fresh kitfo and shiro',
      status: 'PENDING',
      createdAt: past(),
      updatedAt: past(),
    }),
  );
  await assertFails(alice.collection('restaurantApplications').doc('app_rest_1').get());
  await assertFails(
    owner.collection('restaurantApplications').doc('app_rest_1').update({
      status: 'APPROVED',
      reviewedBy: 'owner_x',
      reviewedAt: past(),
      updatedAt: past(),
    }),
  );
  await assertSucceeds(
    admin.collection('restaurantApplications').doc('app_rest_1').update({
      status: 'APPROVED',
      reviewedBy: 'admin_uid',
      reviewedAt: past(),
      reviewNote: 'Verified menu and address',
      updatedAt: past(),
    }),
  );
  // Cannot re-review after APPROVED
  await assertFails(
    admin.collection('restaurantApplications').doc('app_rest_1').update({
      status: 'REJECTED',
      reviewedBy: 'admin_uid',
      reviewedAt: past(),
      updatedAt: past(),
    }),
  );

  // Rider application workflow
  await assertSucceeds(
    alice.collection('riderApplications').doc('app_rider_1').set({
      userId: 'alice',
      fullName: 'Alice Bekele',
      vehicleLabel: 'Motorbike · AA-9988',
      status: 'PENDING',
      createdAt: past(),
      updatedAt: past(),
    }),
  );
  await assertFails(owner.collection('riderApplications').doc('app_rider_1').get());
  await assertSucceeds(
    admin.collection('riderApplications').doc('app_rider_1').update({
      status: 'REJECTED',
      reviewedBy: 'admin_uid',
      reviewedAt: past(),
      reviewNote: 'Missing plate details',
      updatedAt: past(),
    }),
  );

  // Immutable append-only audit logs
  await assertFails(
    alice.collection('adminAuditLogs').doc('log_spoof').set({
      actorUid: 'alice',
      action: 'SUSPEND_USER',
      targetType: 'USER',
      targetId: 'owner_x',
      summary: 'Spoofed audit log',
      createdAt: past(),
    }),
  );
  await assertSucceeds(
    admin.collection('adminAuditLogs').doc('log_1').set({
      actorUid: 'admin_uid',
      action: 'APPROVE_RESTAURANT_APP',
      targetType: 'RESTAURANT_APPLICATION',
      targetId: 'app_rest_1',
      summary: 'Approved Addis Spice House',
      createdAt: past(),
    }),
  );
  await assertSucceeds(admin.collection('adminAuditLogs').get());
  await assertFails(alice.collection('adminAuditLogs').get());
  await assertFails(admin.collection('adminAuditLogs').doc('log_1').update({ summary: 'Tampered' }));
  await assertFails(admin.collection('adminAuditLogs').doc('log_1').delete());
});
