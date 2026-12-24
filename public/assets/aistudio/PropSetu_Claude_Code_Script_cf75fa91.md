# Task: make PropSetu simple, beautiful and free of duplicates

You are working in my GitHub repo `kavyabhandaritech-prog/propsetu-1`. It is a native Android app: Kotlin, Jetpack Compose, Material 3, Room, Firebase Auth and Firestore. It is a rental app for flats, rooms, flatmates and PGs in Mumbai. I am a beginner, so explain things to me in short, simple English.

## Rules for the whole task

1. Start from branch `fix/live-firebase-admin`. If `main` has newer commits, bring them in first and keep both sets of changes. Create a new branch, `feature/simple-ui`. Never push to `main`.
2. Never delete or change real Firebase data yourself. All cleanup must happen inside the app, after I see a preview and confirm it.
3. Do not weaken `firestore.rules`, bypass the admin check, or hardcode my email or UID.
4. Never show owner names, phone numbers or original WhatsApp messages on public screens.
5. Never invent information. If the area, rent or furnishing is unknown, show "Not stated" or hide it.
6. Do not remove features. Move the rarely used ones under "More".
7. Keep `applicationId`, signing settings, routes, Room data and existing `testTag` names, unless a change is truly needed. Room changes need a proper migration.
8. Do not copy the design of any other app or brand. Use free Material icons and the existing images.
9. Work in the phases below. After each one, build, run the tests, fix what failed and commit. Then continue without waiting for me, unless a rule says to ask.
10. `google-services.json` is not in the repo. Do not create a fake one or commit a real one. If you cannot build in this environment, say so clearly. Never say something works if you did not run it.

## Phase 1: No duplicates

Current code: `WhatsAppCandidateCsvEngine.kt`, `BulkImportPipelineEngine.kt`, `MultiGroupWhatsAppImportEngine.kt`, and in `MarketplaceViewModel.kt`: `confirmAndImportWhatsAppCsvCandidates`, `runAutomaticBulkImportPipeline`, `batchDeleteDuplicateWhatsAppCandidates`.

Problem: my older WhatsApp file and the newer `PropSetu App Import.csv` hold the same flats in different wording, so text matching misses many copies. It can also wrongly join two different rooms.

Create ONE shared duplicate checker and use it in CSV import, multi-file import, the automatic pipeline and publishing.

- **Certain duplicate:** same listing code in `sourceReference` (such as `PS-028`), or same `messageHash`. Never store it twice. A newer import of the same code updates the unpublished row, but must not overwrite my edits or ticks.
- **Probable duplicate:** same city, locality, BHK, listing type and rent basis, rent within 5%, deposit within 10% when both are known, AND either the same phone number or strongly similar text. Mark it "Maybe duplicate". Never merge or delete it automatically.
- **Never duplicates of each other:** men and women, single and double sharing, master and common room, full flat and shared room, or different listing codes in the same file.
- Before publishing, check the already public listings too. If a match exists, block publishing and show both side by side with: Update existing, Keep both, Cancel.
- Tapping Import or Publish twice quickly must not create two records.

Add a **Clean up duplicates** screen in Admin:
- Show the imports grouped by file: file name, date and number of rows.
- Let me choose "Keep this file" and "Remove this older file".
- Show how many rows will be removed, with examples, before anything happens.
- Published listings and rows I have edited or ticked are never removed.
- Before removing, export the removed rows as a CSV backup that I can import again.
- Ask for one clear confirmation. Afterwards show removed, kept and failed counts, read back from Firestore.

Tests: importing the 148-row file twice gives 148 records. Men and women rooms with the same rent stay separate. The same flat from two files is flagged. Published rows survive cleanup. A double tap creates one record.

## Phase 2: Design foundation

Feeling: calm, clean, trustworthy and quick. A person who is not good with technology should understand each screen in 5 seconds.

- Keep the navy, amber and emerald colours in `ui/theme`, but use amber only for the main action or something that needs attention. Remove clutter: fewer borders, badges, colours and boxes inside boxes.
- One main button per screen. Everything else is a quiet secondary button or goes under a menu.
- Use a spacing scale of 4, 8, 12, 16, 24 and 32 dp, and one corner style. Body text at least 14 sp, and touch areas at least 48 dp.
- Light and dark mode must both have readable contrast (WCAG AA). Support large font sizes without cut-off text.
- Use simple words. Replace "candidate", "governance", "audit trail", "pipeline", "historical archive" and "staged" with words like "flat", "check", "history" and "saved, not public".
- Write all new text in English and Hindi through the existing localisation.
- Every list needs loading, empty, error and offline states. An empty state explains what to do next in one line with one button.
- Motion is short and useful, and respects the phone's reduced-motion setting.
- Create small reusable components for the listing card, price text, status label, filter bar, empty state and confirm sheet. Split very large screen files as you touch them, without changing behaviour.

## Phase 3: Public screens

**Home:** one search box, four choices (Flats, Rooms, Flatmates, PG), then "New today" and "Near metro" when real data exists. No statistics, marketing text or fake numbers.

**Listing card:** photo, price with its basis ("₹14,500 per person"), one-line title, locality, 2 or 3 key facts, and the date it was last checked. When there is no real photo, use a simple neutral picture that cannot be mistaken for the actual flat.

**Search:** quick filters for budget, locality, type, and men or women. Other filters go in one bottom sheet with a live result count and a clear "Reset".

**Listing page:** photos, price, deposit, available from, key facts, description, then one fixed Contact button at the bottom. Hide sections that have no data.

**Bottom bar:** at most 4 items: Home, Search, Saved, Account. Show an Admin entry only to a verified admin.

## Phase 4: Admin dashboard

Replace the crowded dashboard in `AgencyAndAdminScreens.kt` and the four-section import screen with this:

**Admin home**
- One line at the top: "49 flats to check today" with a **Start checking** button. Use the real count.
- Four simple boxes: To check, Ready, Public, Closed. Tapping one opens that list.
- Two actions: **Upload flats** and **Clean up duplicates**.
- Everything else goes under **More**: members, agencies, reports, history, AI tools.

**Start checking** shows one flat at a time:
- Price with its basis, locality, key facts, my private note, and the original message behind a "Show message" button.
- Call and WhatsApp buttons only when a phone number exists. Otherwise show "No number. Find it in the group" with the date and the first words of the message, and a Copy button.
- Three ticks: Still available, Details correct, Owner agreed.
- Big buttons: **Make public** (works only after all three ticks, a rent and a PIN code), **Not available**, **Skip for now**.
- Swipe must never publish or delete.
- Order: "1 priority" in the notes first, then newest.

**Upload flats:** choose file, preview, import. Show only: new, already there, need a look. Technical details go behind "See details". Normal CSV import must never call AI.

**AI tools:** optional and off by default. When the free limit ends, say "Free AI limit is over for now. Your flats are safe. You can continue without AI."

**Bulk publish:** only for rows where all three ticks were already given one by one.

## Phase 5: Correct wrong information

1. In `convertWhatsAppCandidateToProperty` and the bulk version, the app invents an area when it is missing, such as 1050 sq ft for a 2 BHK. Stop this and show "Area not stated". Check the Firestore rules and models for a minimum area. If a rule must change, show me the change and ask first.
2. PG is always saved as twin sharing, and shared flats as an entire home. Use the real sharing type from the title and text. If unknown, save "Not stated".
3. Missing furnishing becomes "Semi-Furnished". Use "Not stated".
4. Store rent basis (per person, per room, whole flat) as a proper field, and show it everywhere a price appears.
5. New users default to Bengaluru. Ask for the city, or suggest Mumbai.
6. Do not call a listing "Verified" unless I ticked all three checks.

## Phase 6: Check your own work

- Build the debug app and run all unit tests.
- If an emulator or screenshot testing is available, look at Home, Search, listing page, Admin home, Start checking and Upload, in light and dark mode, on a small phone and with large text. Fix anything cut off, crowded or unclear.
- Test these journeys: a guest finds a room; I upload the CSV twice; I check and publish one flat; I close one; the internet goes off in the middle.
- Search the code again for places that show phone numbers, owner names or raw messages publicly.

## At the end, tell me in simple English

1. What changed, in at most 8 short points.
2. What you tested, and what you could not test.
3. The exact steps to install it on my phone.
4. Anything I must decide or do in Firebase.

Push `feature/simple-ui` and open a draft pull request. Do not merge it.

Start now with Phase 1.
