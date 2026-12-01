import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import test from "node:test";
import assert from "node:assert/strict";
import {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} from "@firebase/rules-unit-testing";
import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  runTransaction,
  Timestamp,
  arrayUnion,
  arrayRemove,
} from "firebase/firestore";

const PROJECT_ID = "green-stage-app-test";
const rules = readFileSync(fileURLToPath(new URL("../firestore.rules", import.meta.url)), "utf8");

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: "127.0.0.1",
      port: 8080,
    },
  });
});

test.after(async () => {
  await testEnv?.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = Timestamp.now();
    const futureStart = Timestamp.fromMillis(Date.now() + 86_400_000);
    const futureEnd = Timestamp.fromMillis(Date.now() + 93_600_000);

    await setDoc(doc(db, "users", "student1"), {
      name: "Student One",
      email: "student1@uni.edu",
      accountType: "student",
      interests: ["Technology"],
      followedOrganisationIds: [],
      createdAt: now,
      updatedAt: now,
    });

    await setDoc(doc(db, "users", "student2"), {
      name: "Student Two",
      email: "student2@uni.edu",
      accountType: "student",
      interests: ["AI"],
      followedOrganisationIds: [],
      createdAt: now,
      updatedAt: now,
    });

    await setDoc(doc(db, "users", "org1"), {
      name: "Organiser One",
      email: "org1@uni.edu",
      accountType: "admin",
      interests: [],
      verificationStatus: "verified",
      createdAt: now,
      updatedAt: now,
    });

    await setDoc(doc(db, "users", "uadmin1"), {
      name: "University Admin",
      email: "uadmin1@uni.edu",
      accountType: "university_admin",
      interests: [],
      verificationStatus: "verified",
      createdAt: now,
      updatedAt: now,
    });

    await setDoc(doc(db, "communities", "org1"), {
      name: "Tech Society",
      description: "Campus tech club",
      category: "Technology",
      createdBy: "org1",
      isVerified: true,
      verificationStatus: "verified",
      followerCount: 0,
      createdAt: now,
      updatedAt: now,
    });

    await setDoc(doc(db, "events", "event1"), {
      title: "Kotlin Workshop",
      description: "Learn Kotlin and Compose",
      category: "Technology",
      venue: "Auditorium",
      startAt: futureStart,
      endAt: futureEnd,
      imageUrl: null,
      communityId: "org1",
      createdBy: "org1",
      createdAt: now,
      updatedAt: now,
      isPublished: true,
      approvalStatus: "PUBLISHED",
      capacity: 1,
      confirmedRegistrationCount: 0,
      waitlistedRegistrationCount: 0,
      viewCount: 0,
      isCancelled: false,
    });
  });
});

function student1Db() {
  return testEnv.authenticatedContext("student1", { email: "student1@uni.edu" }).firestore();
}

function student2Db() {
  return testEnv.authenticatedContext("student2", { email: "student2@uni.edu" }).firestore();
}

function org1Db() {
  return testEnv.authenticatedContext("org1", { email: "org1@uni.edu" }).firestore();
}

async function atomicRegister(db, uid, email, name, eventId, status) {
  const regRef = doc(db, "users", uid, "registrations", eventId);
  const eventRef = doc(db, "events", eventId);
  return runTransaction(db, async (tx) => {
    const evSnap = await tx.get(eventRef);
    const data = evSnap.data();
    tx.set(regRef, {
      eventId,
      communityId: "org1",
      studentName: name,
      studentEmail: email,
      registeredAt: Timestamp.now(),
      status,
      ticketToken: `TOK-${uid}`,
      attended: false,
      waitlistPosition: status === "WAITLISTED" ? 1 : null,
    });
    if (status === "CONFIRMED") {
      tx.update(eventRef, {
        confirmedRegistrationCount: (data.confirmedRegistrationCount || 0) + 1,
      });
    } else {
      tx.update(eventRef, {
        waitlistedRegistrationCount: (data.waitlistedRegistrationCount || 0) + 1,
      });
    }
  });
}

test("1. Registration deletion without event counter update is DENIED", async () => {
  const db = student1Db();
  await assertSucceeds(atomicRegister(db, "student1", "student1@uni.edu", "Student One", "event1", "CONFIRMED"));

  // Standalone delete without updating event counter must fail
  await assertFails(deleteDoc(doc(db, "users", "student1", "registrations", "event1")));
});

test("2. Correct atomic cancellation SUCCEEDS and decrements event counter", async () => {
  const db = student1Db();
  await assertSucceeds(atomicRegister(db, "student1", "student1@uni.edu", "Student One", "event1", "CONFIRMED"));

  await assertSucceeds(
    runTransaction(db, async (tx) => {
      const regRef = doc(db, "users", "student1", "registrations", "event1");
      const eventRef = doc(db, "events", "event1");
      const evSnap = await tx.get(eventRef);
      tx.delete(regRef);
      tx.update(eventRef, {
        confirmedRegistrationCount: evSnap.data().confirmedRegistrationCount - 1,
      });
    })
  );

  const evAfter = await getDoc(doc(db, "events", "event1"));
  assert.equal(evAfter.data().confirmedRegistrationCount, 0);
});

test("3. Counter tampering without matching registration is DENIED", async () => {
  const db = student1Db();
  await assertFails(updateDoc(doc(db, "events", "event1"), { confirmedRegistrationCount: 1 }));
  await assertFails(updateDoc(doc(db, "events", "event1"), { confirmedRegistrationCount: 99 }));

  const orgDb = org1Db();
  await assertFails(updateDoc(doc(orgDb, "events", "event1"), { confirmedRegistrationCount: 5, title: "Tampered" }));
});

test("4. Organiser cannot alter student registration identity or ticketToken", async () => {
  const sDb = student1Db();
  await assertSucceeds(atomicRegister(sDb, "student1", "student1@uni.edu", "Student One", "event1", "CONFIRMED"));

  const orgDb = org1Db();
  const regRef = doc(orgDb, "users", "student1", "registrations", "event1");
  await assertFails(updateDoc(regRef, { studentEmail: "hacked@uni.edu" }));
  await assertFails(updateDoc(regRef, { ticketToken: "FAKE-TOKEN" }));
  await assertFails(updateDoc(regRef, { studentName: "Other Name" }));
});

test("5. Invalid registration status transitions and student self-attendance are DENIED; valid check-in SUCCEEDS", async () => {
  const sDb = student1Db();
  await assertSucceeds(atomicRegister(sDb, "student1", "student1@uni.edu", "Student One", "event1", "CONFIRMED"));

  const regRefStudent = doc(sDb, "users", "student1", "registrations", "event1");
  // Student cannot mark themselves attended
  await assertFails(updateDoc(regRefStudent, { attended: true, attendedAt: Timestamp.now(), checkedInBy: "student1" }));

  const orgDb = org1Db();
  const regRefOrg = doc(orgDb, "users", "student1", "registrations", "event1");
  // Invalid status transition CONFIRMED -> WAITLISTED or CANCELLED
  await assertFails(updateDoc(regRefOrg, { status: "WAITLISTED", waitlistPosition: 1 }));
  await assertFails(updateDoc(regRefOrg, { status: "CANCELLED" }));

  // Valid check-in succeeds
  await assertSucceeds(
    updateDoc(regRefOrg, {
      attended: true,
      attendedAt: Timestamp.now(),
      checkedInBy: "org1",
    })
  );

  // Student 2 waitlisted promotion without updating event counter is DENIED
  const s2Db = student2Db();
  await assertSucceeds(atomicRegister(s2Db, "student2", "student2@uni.edu", "Student Two", "event1", "WAITLISTED"));
  await assertFails(updateDoc(doc(orgDb, "users", "student2", "registrations", "event1"), { status: "CONFIRMED", waitlistPosition: null }));
});

test("6. Arbitrary followerCount modifications are DENIED; atomic follow/unfollow SUCCEEDS", async () => {
  const db = student1Db();
  // Standalone followerCount manipulation must fail
  await assertFails(updateDoc(doc(db, "communities", "org1"), { followerCount: 500 }));
  await assertFails(updateDoc(doc(db, "communities", "org1"), { followerCount: 1 }));

  // Atomic follow (+1 with user doc update) succeeds
  await assertSucceeds(
    runTransaction(db, async (tx) => {
      const userRef = doc(db, "users", "student1");
      const commRef = doc(db, "communities", "org1");
      const commSnap = await tx.get(commRef);
      tx.update(userRef, {
        followedOrganisationIds: arrayUnion("org1"),
        updatedAt: Timestamp.now(),
      });
      tx.update(commRef, {
        followerCount: (commSnap.data().followerCount || 0) + 1,
      });
    })
  );

  // Atomic unfollow (-1 with user doc update) succeeds
  await assertSucceeds(
    runTransaction(db, async (tx) => {
      const userRef = doc(db, "users", "student1");
      const commRef = doc(db, "communities", "org1");
      const commSnap = await tx.get(commRef);
      tx.update(userRef, {
        followedOrganisationIds: arrayRemove("org1"),
        updatedAt: Timestamp.now(),
      });
      tx.update(commRef, {
        followerCount: Math.max(0, (commSnap.data().followerCount || 0) - 1),
      });
    })
  );
});

test("7. Arbitrary viewCount inflation by student is DENIED", async () => {
  const db = student1Db();
  await assertFails(updateDoc(doc(db, "events", "event1"), { viewCount: 1 }));
  await assertFails(updateDoc(doc(db, "events", "event1"), { viewCount: 999999 }));
});

test("8. Unauthorized role elevation and cross-user private registration access are DENIED", async () => {
  const db = student1Db();
  await assertFails(updateDoc(doc(db, "users", "student1"), { accountType: "university_admin" }));
  await assertFails(getDoc(doc(db, "users", "student2", "registrations", "event1")));
});
