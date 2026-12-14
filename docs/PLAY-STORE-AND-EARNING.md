# Publishing MySelavu on Google Play, and earning from it without collecting data

_Written for MySelavu's owner. Rules change; always check the current Play Console help pages._

## Part 1: Before you start

- **Decide the app name and package.** The package `com.myselavu.app` can never change after the first upload.
  Check nobody else uses the name "MySelavu" on Play.
- **Keep your signing key safe** (`myselavu-release.jks` + passwords). Play will ask you to enroll in **Play App Signing**:
  Google then signs the copies users download, and your key becomes the *upload key*. If you ever lose the upload key,
  Google can reset it, which is another reason to use Play App Signing.
- **Important:** the Play version is signed by Google, so it can't be installed *over* the GitHub APK. Before switching,
  make a backup in the app, uninstall the GitHub version, install from Play, and restore the backup.

## Part 2: Step by step

1. **Create a developer account:** https://play.google.com/console → *Personal* account → pay the **one-time US$25 fee**
   → verify your identity (government ID) and a phone number. Takes a few days.
   - If you'll sell anything (paid app or in-app purchase), you also set up a **payments profile** (merchant account).
     Google then shows your **name and address** publicly on the store listing. Use an address you're comfortable showing
     (some developers use a business/office address).
2. **Create the app:** *All apps → Create app* → name "MySelavu", language English (add Tamil later), *App*, *Free* or *Paid*.
   ⚠️ A free app can **never** later become a paid app. You *can* add in-app purchases to a free app at any time.
3. **Set up the app (Dashboard checklist):**
   - **Privacy policy URL:** `https://github.com/abbastatistician2026-a11y/MySelavu/blob/main/docs/PRIVACY.md`
   - **App access:** "All functionality is available without special access".
   - **Ads:** "No, my app does not contain ads".
   - **Content rating:** fill the questionnaire (Utility / Productivity, no violence, no user content) → usually *Everyone*.
   - **Target audience:** 18 and over.
   - **Data safety:** "No data collected" and "No data shared". (True: the app has no internet permission, so nothing is sent anywhere.)
     Questions about encryption in transit don't apply because nothing is transmitted. You can mention that users can delete their data in the app.
   - **Financial features declaration:** choose "personal budgeting / money management"; it does **not** offer loans,
     banking, payments, crypto or trading.
   - **Government app:** No.
4. **Store listing:**
   - Short description (80 chars), e.g. *"Offline salary, budget & expense tracker in ₹. Tamil & English. No ads, no data collection."*
   - Full description: list the features (salary repeats monthly, categories, colour warnings, Excel export, backup, Tamil).
   - App icon 512×512 PNG, feature graphic 1024×500 PNG, at least 2 phone screenshots (use `docs/screenshots`).
   - Category: *Finance*. Contact email (required, shown publicly).
   - Add a **Tamil translation** of the listing; it helps Tamil users find it.
5. **Closed testing (required for new personal accounts):** currently you must run a closed test with
   **at least 12 testers who stay opted in for 14 continuous days** before you can apply for production.
   - *Testing → Closed testing → Create track* → add testers' Gmail addresses (friends, family, colleagues).
   - Upload `MySelavu-v1.x.x-play-store.aab` from the GitHub Releases page.
   - Share the opt-in link; ask testers to install and **keep it installed for 14 days**, and to send you feedback.
6. **Apply for production** (*Dashboard → Apply for production*): answer the questions about your test. Review usually takes a few days.
7. **Every update:** run the release workflow with a higher version (e.g. 1.1.0), upload the new `.aab` to
   *Production → Create new release*, write "What's new", roll out. Start with a **staged rollout** (e.g. 20%) for safety.

## Part 3: Earning money without collecting data

MySelavu's promise is "no internet, no data collection". These options keep that promise:

| Option | How it works | Keeps "no data"? | Notes |
|---|---|---|---|
| **1. Paid app** (e.g. ₹49–₹99 once) | Users pay on Play before installing | ✅ Yes, Google handles payment | Simplest. Fewer downloads. Can't switch a free app to paid later. |
| **2. Free + one-time "Pro" unlock** (recommended) | Core app free; a one-time in-app purchase (e.g. ₹99) unlocks extras (Excel export by date range, more themes, widgets, future features) | ✅ Yes, if done with Google Play Billing | Most popular model. Needs code changes: Play Billing library. **Must check** it doesn't add the INTERNET permission (the cloud build would catch it); billing talks to the Play Store app on the phone, not to your server. No server needed if you verify purchases on the device. |
| **3. "Support the developer" tips** | Optional in-app purchases (₹29 / ₹99 / ₹199) that unlock nothing or just a thank-you badge | ✅ Yes (Play Billing) | Inside the app, tips **must** go through Google Play Billing. External donation links (UPI, Buy Me a Coffee) are allowed on your **website / GitHub page**, not as in-app payment buttons. |
| **4. Ads** (AdMob etc.) | Show adverts | ❌ **No**: ad SDKs need internet and collect device identifiers | Not recommended: breaks the app's main promise and Play's "Data safety" would have to list data collection. |
| **5. Sell elsewhere** | Sell a supporter version or sponsorship via GitHub Sponsors / your website | ✅ | Keep the app itself free of payment links. |

**Money and tax (India):** Google pays you monthly to your bank account once you cross the payout threshold, after
its service fee (at the time of writing 15% on your first US$1 million of earnings each year, after you enroll in that
tier in Play Console; check the current rate there). App income is taxable: talk to a chartered accountant about income tax
and whether GST applies to you.

**Realistic expectations:** most finance apps earn little until they have thousands of users. The money comes from
being genuinely useful, getting good reviews and steady downloads, not from day one.

## Part 4: Running the app successfully (without any user data)

- **Learn from reviews, not tracking.** Reply to every Play review; add an in-app "Send feedback" button that opens the
  user's email app (no internet permission needed). Use GitHub Issues for bug reports.
- **Crash reports without an SDK:** Play Console's *Android vitals* shows crashes and ANRs collected by Google Play itself,
  so you don't need Firebase/Crashlytics (which would add data collection).
- **Keep up with Google's yearly rules:** each year Play requires apps to target a recent Android version (around August).
  Plan one maintenance update per year. The project already targets the latest Android.
- **Test before release:** keep using the TEST app (Developer tools → demo data, time travel), then release.
  Use staged rollouts and you can halt a bad update.
- **Store listing optimisation (ASO):** good screenshots, Tamil listing, keywords like "salary budget", "expense tracker Tamil",
  "offline", "no ads", "₹ budget". Ask happy users for reviews.
- **Trust is your selling point:** "No internet permission. No ads. No data collection." Put it in the first line of the listing.
- **Protect yourself:** keep the signing key and passwords backed up in two places; enable 2-step verification on your
  Google and GitHub accounts; never commit secrets to the repository.
- **Support:** a simple FAQ page (the README's "Real-life situations" table is a good start) cuts down repeated questions.
