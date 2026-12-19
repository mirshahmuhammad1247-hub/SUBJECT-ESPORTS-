import { initializeApp, cert, getApps } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";

const BOOTSTRAPPED_ADMIN_EMAIL = "mirshahmuhammad1247@gmail.com";
const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-subjecte-3dbaa4aa-d52f-49de-93a7-bdcc7978da57";

function getAdminApp() {
  if (getApps().length > 0) return getApps()[0];
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (!raw) throw new Error("FIREBASE_SERVICE_ACCOUNT_JSON is not configured.");
  return initializeApp({ credential: cert(JSON.parse(raw)) });
}

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "Method not allowed" });
  }

  try {
    const authHeader = req.headers.authorization || "";
    const match = authHeader.match(/^Bearer\s+(.+)$/i);
    if (!match) {
      return res.status(401).json({ error: "Missing Bearer ID token" });
    }

    const app = getAdminApp();
    const auth = getAuth(app);
    const db = getFirestore(app, DATABASE_ID);
    const messaging = getMessaging(app);

    const decoded = await auth.verifyIdToken(match[1]);
    const isBootstrappedAdmin =
      decoded.email === BOOTSTRAPPED_ADMIN_EMAIL && decoded.email_verified === true;

    let isAdmin = isBootstrappedAdmin;
    if (!isAdmin) {
      const userSnap = await db.collection("users").doc(decoded.uid).get();
      const userData = userSnap.exists ? userSnap.data() : null;
      isAdmin = Boolean(userData && userData.role === "admin" && userData.banned !== true);
    }

    if (!isAdmin) {
      return res.status(403).json({ error: "Admin role required" });
    }

    const { topic, userId, title, body, type } = req.body || {};
    if (!title || !body) {
      return res.status(400).json({ error: "Missing title or body" });
    }

    if (topic) {
      const allowedTopics = new Set(["main_gc", "daily_scrims"]);
      if (!allowedTopics.has(topic)) {
        return res.status(400).json({ error: "Unsupported FCM topic" });
      }
      const messageId = await messaging.send({
        topic,
        notification: {
          title: String(title).slice(0, 140),
          body: String(body).slice(0, 180)
        },
        data: {
          type: String(type || "general")
        }
      });
      return res.status(200).json({ ok: true, messageId });
    }

    if (userId) {
      const targetSnap = await db.collection("users").doc(String(userId)).get();
      const token = targetSnap.exists ? targetSnap.data()?.fcmToken : "";
      if (!token) {
        return res.status(200).json({ ok: true, skipped: "No FCM token registered for user" });
      }
      const messageId = await messaging.send({
        token,
        notification: {
          title: String(title).slice(0, 140),
          body: String(body).slice(0, 180)
        },
        data: {
          type: String(type || "general")
        }
      });
      return res.status(200).json({ ok: true, messageId });
    }

    return res.status(400).json({ error: "Provide either topic or userId" });
  } catch (err) {
    console.error("Push dispatch error:", err);
    return res.status(500).json({ error: err.message || "Internal error" });
  }
}
