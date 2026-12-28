const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_A = "student_a";
const STUDENT_B = "student_b";
const BUSINESS_A = "business_a";
const FARMER_A = "farmer_a";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = () => new Date(Date.now() - 5000);

async function seedUser(uid, profession, name = "Test User") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastTs();
    await db.collection("users").doc(uid).set({
      userId: uid,
      displayName: name,
      mobileNumber: "+919876543210",
      profession,
      subcategory: "General",
      bio: "",
      location: "Lucknow",
      onboardingCompleted: true,
      phoneVerified: true,
      publicProfile: true,
      allowMessageRequests: true,
      showLocation: true,
      spamProtection: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("professions").doc(profession).collection("profiles").doc(uid).set({
      userId: uid,
      profession,
      fullName: name,
      subcategory: "General",
      bio: "",
      location: "Lucknow",
      skills: [],
      interests: [],
      achievements: [],
      avatarKey: profession.toLowerCase(),
      coverKey: profession.toLowerCase(),
      publicProfile: true,
      showLocation: true,
      allowMessageRequests: true,
      verified: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(STUDENT_A).get());
  await assertFails(unauth.collection("professions").doc("STUDENT").collection("posts").get());
  await assertFails(unauth.collection("professions").doc("BUSINESS").collection("profiles").get());
});

test("Private user doc enforces owner-only access and immutable profession", async () => {
  await seedUser(STUDENT_A, "STUDENT", "Aarav");
  await seedUser(STUDENT_B, "STUDENT", "Diya");
  const studentADb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const studentBDb = testEnv.authenticatedContext(STUDENT_B).firestore();

  // Owner can read own account; other user cannot
  await assertSucceeds(studentADb.collection("users").doc(STUDENT_A).get());
  await assertFails(studentBDb.collection("users").doc(STUDENT_A).get());
  await assertFails(studentADb.collection("users").get());

  // Cannot mutate profession after creation
  await assertFails(
    studentADb.collection("users").doc(STUDENT_A).update({
      profession: "BUSINESS",
      updatedAt: pastTs(),
    })
  );

  // Can update allowed preference fields
  await assertSucceeds(
    studentADb.collection("users").doc(STUDENT_A).update({
      bio: "Preparing for boards",
      updatedAt: pastTs(),
    })
  );
});

test("Strict backend isolation: Student, Business, and Farmer cannot cross networks", async () => {
  await seedUser(STUDENT_A, "STUDENT", "Aarav");
  await seedUser(BUSINESS_A, "BUSINESS", "Rohan");
  await seedUser(FARMER_A, "FARMER", "Mahesh");

  const ts = pastTs();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("professions").doc("BUSINESS").collection("posts").doc("biz_post_1").set({
      authorId: BUSINESS_A,
      authorName: "Rohan",
      authorSubcategory: "Startup Founder",
      profession: "BUSINESS",
      postType: "TEXT",
      content: "Q4 cash flow checklist",
      tags: [],
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("professions").doc("FARMER").collection("communities").doc("jalaun_1").set({
      creatorId: FARMER_A,
      name: "Jalaun Farmers",
      description: "Regional crop advisories",
      category: "Regional",
      profession: "FARMER",
      membersCount: 1,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const studentDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const businessDb = testEnv.authenticatedContext(BUSINESS_A).firestore();
  const farmerDb = testEnv.authenticatedContext(FARMER_A).firestore();

  // Student denied from Business & Farmer posts, profiles, and communities
  await assertFails(studentDb.collection("professions").doc("BUSINESS").collection("posts").get());
  await assertFails(studentDb.collection("professions").doc("BUSINESS").collection("posts").doc("biz_post_1").get());
  await assertFails(studentDb.collection("professions").doc("FARMER").collection("communities").get());
  await assertFails(studentDb.collection("professions").doc("FARMER").collection("profiles").get());

  // Farmer denied from Business posts
  await assertFails(farmerDb.collection("professions").doc("BUSINESS").collection("posts").get());

  // Business allowed in Business; Farmer allowed in Farmer
  await assertSucceeds(businessDb.collection("professions").doc("BUSINESS").collection("posts").get());
  await assertSucceeds(farmerDb.collection("professions").doc("FARMER").collection("communities").get());
});

test("Same-profession posts, comments, likes, and document ID exclusion work", async () => {
  await seedUser(STUDENT_A, "STUDENT", "Aarav");
  await seedUser(STUDENT_B, "STUDENT", "Diya");
  const studentADb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const studentBDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const ts = pastTs();

  await assertSucceeds(
    studentADb.collection("professions").doc("STUDENT").collection("posts").doc("post_1").set({
      authorId: STUDENT_A,
      authorName: "Aarav",
      authorSubcategory: "Class 12 PCB",
      profession: "STUDENT",
      postType: "TEXT",
      content: "Organic chemistry reaction summary",
      tags: ["#Class12PCB"],
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    studentADb.collection("professions").doc("STUDENT").collection("posts").doc("post_bad").set({
      id: "post_bad",
      authorId: STUDENT_A,
      authorName: "Aarav",
      authorSubcategory: "Class 12 PCB",
      profession: "STUDENT",
      postType: "TEXT",
      content: "Bad payload",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student B can comment and like Student A's post
  await assertSucceeds(
    studentBDb.collection("professions").doc("STUDENT").collection("posts").doc("post_1")
      .collection("likes").doc(STUDENT_B).set({
        userId: STUDENT_B,
        profession: "STUDENT",
        createdAt: ts,
      })
  );
  await assertSucceeds(
    studentBDb.collection("professions").doc("STUDENT").collection("posts").doc("post_1")
      .collection("comments").doc("c1").set({
        authorId: STUDENT_B,
        authorName: "Diya",
        authorSubcategory: "Class 12 PCB",
        profession: "STUDENT",
        text: "Super helpful, thanks!",
        createdAt: ts,
      })
  );

  // Student B cannot delete Student A's post
  await assertFails(
    studentBDb.collection("professions").doc("STUDENT").collection("posts").doc("post_1").delete()
  );
});

test("Request-first conversations enforce participant privacy and receiver-only accept", async () => {
  await seedUser(STUDENT_A, "STUDENT", "Aarav");
  await seedUser(STUDENT_B, "STUDENT", "Diya");
  const studentADb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const studentBDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const ts = pastTs();
  const convId = "student_a_student_b";

  await assertSucceeds(
    studentADb.collection("professions").doc("STUDENT").collection("conversations").doc(convId).set({
      participantIds: [STUDENT_A, STUDENT_B],
      requesterId: STUDENT_A,
      requesterName: "Aarav",
      receiverId: STUDENT_B,
      receiverName: "Diya",
      profession: "STUDENT",
      status: "REQUESTED",
      starredBy: [],
      lastMessage: "Hi Diya!",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Requester cannot self-accept their own request
  await assertFails(
    studentADb.collection("professions").doc("STUDENT").collection("conversations").doc(convId).update({
      status: "ACCEPTED",
      updatedAt: pastTs(),
    })
  );

  // Receiver can accept
  await assertSucceeds(
    studentBDb.collection("professions").doc("STUDENT").collection("conversations").doc(convId).update({
      status: "ACCEPTED",
      updatedAt: pastTs(),
    })
  );

  // Filtered participantIds query succeeds; unfiltered query fails
  await assertSucceeds(
    studentADb.collection("professions").doc("STUDENT").collection("conversations")
      .where("participantIds", "array-contains", STUDENT_A).get()
  );
  await assertFails(
    studentADb.collection("professions").doc("STUDENT").collection("conversations").get()
  );
});

test("Reject future timestamp spoofing", async () => {
  await seedUser(STUDENT_A, "STUDENT", "Aarav");
  const studentADb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const future = new Date(Date.now() + 60000);

  await assertFails(
    studentADb.collection("professions").doc("STUDENT").collection("posts").doc("future_post").set({
      authorId: STUDENT_A,
      authorName: "Aarav",
      authorSubcategory: "Class 12 PCB",
      profession: "STUDENT",
      postType: "TEXT",
      content: "Spoofed time",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: future,
      updatedAt: future,
    })
  );
});
