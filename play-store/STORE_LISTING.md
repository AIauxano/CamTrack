# CamTrack — Google Play Store Listing & Policy Form Copy

All metadata below complies with Google Play Developer Program policies (title ≤ 30 characters, no emojis, no ALL CAPS, no promotional buzzwords, truthful feature descriptions).

---

## 1. Main Store Listing

- **App Name (max 30 chars):**
  `CamTrack`
- **Package ID:**
  `com.aistudio.camtrack.krmxvp`
- **Category:**
  `Business`
- **Tags:**
  `Logistics`, `Delivery`, `Business tools`, `Maps & Navigation`

### Short Description (max 80 chars — 77 chars)
`Track packages across Cameroon with live routes, status alerts & carrier GPS.`

### Full Description (English)
```text
CamTrack helps local shops, online vendors, and delivery carriers across Cameroon manage and track package deliveries from pickup to handoff.

Built for Cameroon's delivery network—connecting Douala, Yaoundé, Bafoussam, Bamenda, Buea, Limbe, Kribi, Garoua, Maroua, Ngaoundéré, Bertoua, Ebolowa, and neighboring corridors—CamTrack keeps vendors, couriers, and receivers informed at every milestone.

Key Features:
• Active Shipment Dashboard: View all shipments in one place with unique tracking IDs, status badges (Pending, Picked Up, In Transit, Out for Delivery, Delivered), search, and status filters.
• Fast Shipment Creation: Record sender and receiver names, phone numbers, origin and destination cities, pickup details, and package notes directly to cloud storage.
• Real-Time Status Updates & Alerts: Update shipment progress and receive instant local notifications when delivery milestones change.
• Interactive Cameroon Route Map: Inspect pickup markers, destination markers, and road-following delivery corridors across Streets, Satellite, and Terrain map surfaces.
• Live Carrier Phone GPS Tracking: Carriers can turn on live GPS broadcasting during an active delivery so receivers see real-time carrier coordinates on the map and receive one-tap map pins via WhatsApp or SMS.
• Cloud Sync with Google Sign-In: Sign in securely with your Google account to keep shipment records backed up across devices.

---
Version Française :
CamTrack aide les commerçants locaux, vendeurs en ligne et livreurs au Cameroun à créer, suivre et partager l'état de leurs colis entre Douala, Yaoundé, Bafoussam, Bamenda, Buea, Kribi, Garoua, Maroua et d'autres villes. Suivez chaque colis en temps réel avec notifications, cartes interactives (Rues, Satellite, Relief) et partage GPS en direct du livreur.
```

---

## 2. Google Play Data Safety Form Answers

Use these exact responses when completing **App content → Data safety** in Play Console:

1. **Does your app collect or share any of the required user data types?**
   - **Yes**
2. **Is all of the user data collected by your app encrypted in transit?**
   - **Yes** (HTTPS / TLS via Firebase Auth, Cloud Firestore, and map tile servers)
3. **Do you provide a way for users to request that their data is deleted?**
   - **Yes** (link to your Privacy Policy URL, which explains deletion requests and in-app shipment deletion)
4. **Data Types Collected:**
   - **Personal info → Name & Email address**:
     - Collected? **Yes** (from Google Sign-In and vendor-entered sender/receiver names)
     - Shared? **No**
     - Required or optional? **Required** (for account sign-in)
     - Purpose: **App functionality**, **Account management**
   - **Personal info → Phone number**:
     - Collected? **Yes** (sender and receiver phone numbers entered for package delivery contact)
     - Shared? **No**
     - Required or optional? **Optional** (user-entered per shipment)
     - Purpose: **App functionality**
   - **Location → Approximate location & Precise location**:
     - Collected? **Yes** (only when a carrier explicitly activates Live Carrier GPS Tracking on an active shipment)
     - Shared? **No** (stored in the user's Firestore shipment record; shared with receivers only when the user taps Share)
     - Required or optional? **Optional** (user chooses whether to enable GPS broadcasting)
     - Purpose: **App functionality**

---

## 3. Permissions & App Content Disclosures

- **Location Permission (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`):**
  - Foreground only (CamTrack does **not** request `ACCESS_BACKGROUND_LOCATION`).
  - Used strictly when the carrier taps **Start Live GPS** to broadcast current delivery coordinates for a shipment.
- **Notifications (`POST_NOTIFICATIONS`):**
  - Optional runtime permission used to alert the user when a shipment status changes.
- **Ads:**
  - Declare **No, my app does not contain ads**.
- **App Access (for Google Play Reviewers):**
  - Select **All or some functionality is restricted** → Explain that users sign in with a standard Google account via Google Sign-In to create and manage shipments.

---

## 4. Store Graphics Checklist

- **App Icon (512 × 512 PNG):** Export high-res version from `app/src/main/res/mipmap-xxxhdpi/` or your launcher artwork.
- **Feature Graphic (1024 × 500 PNG):** Included at `play-store/assets/feature_graphic_1024x500.png`.
- **Phone Screenshots (minimum 2, 16:9 or 9:16):** Capture screenshots of:
  1. Active Shipments Dashboard
  2. Create New Shipment Dialog
  3. Shipment Detail & Live Carrier GPS Tracking Card
  4. Interactive Cameroon Route Map (Streets & Satellite views)
