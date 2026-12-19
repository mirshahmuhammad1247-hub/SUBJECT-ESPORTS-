import { initializeApp, cert } from "firebase-admin/app";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";

const rawCreds = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
if (!rawCreds) {
  console.error("Missing FIREBASE_SERVICE_ACCOUNT_JSON environment variable.");
  process.exit(1);
}

const serviceAccount = JSON.parse(rawCreds);
const databaseId =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-subjecte-3dbaa4aa-d52f-49de-93a7-bdcc7978da57";
const forceRun = process.env.FORCE_RUN === "true";

const app = initializeApp({ credential: cert(serviceAccount) });
const db = getFirestore(app, databaseId);
const messaging = getMessaging(app);

function getLocalParts(date, timeZone) {
  const dtf = new Intl.DateTimeFormat("en-US", {
    timeZone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false
  });
  const parts = Object.fromEntries(dtf.formatToParts(date).map((p) => [p.type, p.value]));
  const hour = parts.hour === "24" ? 0 : Number(parts.hour);
  const minute = Number(parts.minute);
  return {
    dateKey: `${parts.year}-${parts.month}-${parts.day}`,
    weekday: parts.weekday.toUpperCase().slice(0, 3),
    minutesOfDay: hour * 60 + minute,
    timeLabel: `${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`
  };
}

async function run() {
  const schedRef = db.collection("schedules").doc("dailyScrimsMain");
  const schedSnap = await schedRef.get();

  if (!schedSnap.exists) {
    console.log("No schedules/dailyScrimsMain document found. Skipping.");
    return;
  }

  const schedule = schedSnap.data();
  if (!schedule.active && !forceRun) {
    console.log("Daily scrims schedule is paused (active=false).");
    return;
  }

  const timeZone = schedule.timezone || "Asia/Karachi";
  const now = new Date();
  const localNow = getLocalParts(now, timeZone);

  const activeDays = Array.isArray(schedule.days)
    ? schedule.days.map((d) => String(d).toUpperCase().slice(0, 3))
    : [];

  if (!forceRun && activeDays.length > 0 && !activeDays.includes(localNow.weekday)) {
    console.log(`Weekday ${localNow.weekday} not in active days (${activeDays.join(",")}).`);
    return;
  }

  const [schedHourStr, schedMinStr] = String(schedule.time || "20:00").split(":");
  const schedMinutes = Number(schedHourStr || 20) * 60 + Number(schedMinStr || 0);
  const delta = localNow.minutesOfDay - schedMinutes;

  // Trigger within [0, 45] minute window to tolerate GitHub Actions cron jitter
  if (!forceRun && (delta < 0 || delta > 45)) {
    console.log(
      `Outside schedule window: now=${localNow.timeLabel} (${timeZone}), target=${schedule.time}.`
    );
    return;
  }

  if (!forceRun && schedule.lastRunAt && typeof schedule.lastRunAt.toDate === "function") {
    const lastLocal = getLocalParts(schedule.lastRunAt.toDate(), timeZone);
    if (lastLocal.dateKey === localNow.dateKey) {
      console.log(`Already executed today (${localNow.dateKey} in ${timeZone}). Skipping.`);
      return;
    }
  }

  let tournamentLink = "Check the Events tab in Subject Esports";
  if (schedule.tournamentId) {
    const tourSnap = await db.collection("tournaments").doc(schedule.tournamentId).get();
    if (tourSnap.exists) {
      const t = tourSnap.data();
      tournamentLink = `${t.title} (${t.mode || "Free Fire"})`;
    }
  }

  const template =
    schedule.template ||
    "DAILY SCRIMS OPEN! Room ID & Pass drop 15 mins before {time}. Event: {tournamentLink}";
  const messageBody = template
    .replaceAll("{time}", schedule.time || "20:00")
    .replaceAll("{date}", localNow.dateKey)
    .replaceAll("{tournamentLink}", tournamentLink)
    .slice(0, 3000);

  const title = `Daily Scrims • ${localNow.dateKey}`;

  const announcementRef = db.collection("announcements").doc();
  await announcementRef.set({
    title: title.slice(0, 140),
    body: messageBody,
    pinned: false,
    postType: "daily_scrims",
    tournamentId: schedule.tournamentId || "",
    createdBy: "system_scheduler",
    createdAt: FieldValue.serverTimestamp()
  });

  await db.collection("notifications").doc().set({
    userId: "ALL",
    title: title.slice(0, 140),
    body: messageBody.slice(0, 500),
    notifType: "daily_scrims",
    referenceId: announcementRef.id,
    read: false,
    createdAt: FieldValue.serverTimestamp()
  });

  let pushResult = "not_sent";
  try {
    await messaging.send({
      topic: "daily_scrims",
      notification: {
        title: title.slice(0, 140),
        body: messageBody.slice(0, 180)
      },
      data: {
        type: "daily_scrims",
        referenceId: announcementRef.id
      }
    });
    pushResult = "fcm_topic_sent";
  } catch (pushErr) {
    console.warn("FCM topic broadcast failed (non-fatal):", pushErr.message);
    pushResult = `fcm_error:${pushErr.message}`.slice(0, 120);
  }

  await schedRef.update({
    lastRunAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  });

  await db.collection("scrimLogs").doc().set({
    scheduleId: "dailyScrimsMain",
    status: "success",
    message: `Posted Daily Scrims to Main GC (${localNow.dateKey} ${localNow.timeLabel} ${timeZone}, ${pushResult})`,
    executedAt: FieldValue.serverTimestamp()
  });

  console.log("Daily Scrims auto-post completed:", announcementRef.id);
}

run().catch(async (err) => {
  console.error("Daily scrims scheduler error:", err);
  try {
    await db.collection("scrimLogs").doc().set({
      scheduleId: "dailyScrimsMain",
      status: "error",
      message: String(err.message || err).slice(0, 500),
      executedAt: FieldValue.serverTimestamp()
    });
  } catch (_) {}
  process.exit(1);
});
