# PropSetu: admin dashboard and import prompts

Paste these into Google AI Studio **one at a time**. Test after each one before going on.
Before starting, save a copy of the app or push it to GitHub, so you can go back.

---

## Prompt 1: Check the app first (no changes)

```
Do not change any code yet. Read the whole app and tell me:
1. Where are listings stored now: hardcoded in a file, localStorage, or a real database? Name the file.
2. List every field a listing has, with its type and an example value.
3. Which components show listings, and which search or filters use which fields?
4. Is there any login? How is it checked?
5. What must change so that a listing added by an admin is seen by every visitor on every device?
Answer in simple English.
```

If the answer to 1 is "hardcoded" or "localStorage", listings you add will not reach other visitors. Prompt 2 fixes this.

---

## Prompt 2: Database and admin login

```
Set up shared storage and a secure admin login. Keep the current public design unchanged.

DATABASE
- Use Firebase Firestore. If the app already has a real shared database, keep that and apply the same rules there.
- Collection "listings": public details only. Keep the app's existing field names. Add any of these that are missing:
  listingCode, title, purpose ("rent" or "sale"), propertyType, bhk, price (number, in rupees), deposit (number), areaSqft (number), furnishing, floor, locality, city, availableFrom, description, photoUrls (list), status ("draft", "published" or "closed"), createdAt, updatedAt.
- Collection "listingPrivate", using the same document ID: ownerName, ownerPhone, sourceMessage, notes.
- Move the existing listings into the database without losing any. Mark demo listings as "draft".
- Public pages load only listings with status "published".

ADMIN LOGIN
- Page /admin with Google sign-in through Firebase Authentication.
- The only admin is kavyabhandaritech@gmail.com. Any other account sees "You do not have access" and is signed out.
- Do not create a password in the code. Hiding the admin button is not security: the database rules must enforce access.

FIRESTORE RULES
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isAdmin() {
      return request.auth != null
        && request.auth.token.email == 'kavyabhandaritech@gmail.com'
        && request.auth.token.email_verified == true;
    }
    match /listings/{id} {
      allow read: if resource.data.status == 'published' || isAdmin();
      allow write: if isAdmin();
    }
    match /listingPrivate/{id} {
      allow read, write: if isAdmin();
    }
  }
}
If the app stores other data, add rules for it too, without opening it to everyone.

At the end, list the steps I must do by hand in the Firebase console.
```

---

## Prompt 3: Admin dashboard

```
Build the dashboard at /admin. It must work well on a phone.
- Top: counts of published, draft and closed listings.
- List of all listings with search, and filters for status, purpose, BHK and locality.
- "Add listing" form with all listing fields. Required: purpose, propertyType, price, locality, city.
- Edit, Publish, Unpublish and Mark as closed on each listing.
- Delete must ask for confirmation.
- Select many listings, then publish or close them together.
- Show ownerName and ownerPhone only inside /admin, labelled "Private".
- Show clear success and error messages. Never say "Saved" unless the database confirmed it.
```

---

## Prompt 4: CSV import and WhatsApp import

```
Add an "Import" page inside /admin with two tabs. Both use the same review screen.

TAB 1: CSV
- Upload a .csv file, plus a "Download template" button.
- Template columns, in this order:
  listing_code,title,purpose,property_type,bhk,price,deposit,area_sqft,furnishing,floor,locality,city,available_from,description,photo_urls,owner_name,owner_phone
- Use a proper CSV parser (PapaParse). Support commas inside quotes, Hindi text (UTF-8) and blank cells.
- Several photo_urls in one cell are separated by |
- If headers differ, let me match each column to a field.

TAB 2: WhatsApp
- Paste messages or upload the exported chat .txt file.
- Support Android and iPhone export formats, multi-line messages, and English, Hindi and Hinglish.
- Ignore system messages, greetings and "<Media omitted>".
- One message can contain several flats: create one row for each.
- Use Gemini on the server side to extract the fields as JSON. The API key must never be in browser code.
- Process long chats in small batches with a progress bar.
- Never guess. If a detail is not in the message, leave it blank.
- Convert prices to plain rupees: 15k = 15000, 45 lakh = 4500000, 1.2 cr = 12000000. If the unit is unclear, leave price blank and flag it.
- Messages from people LOOKING for a flat are not listings. Put them in a separate "Requirements" list.
- Keep the original message in sourceMessage, for admin only.

REVIEW SCREEN (nothing is saved before this)
- Editable table. Red = required detail missing. Yellow = unsure or possible duplicate.
- Possible duplicate = same listing_code, or same ownerPhone + locality + bhk + price.
- For a duplicate, let me choose Skip, Update existing or Add as new.
- Show the original message next to its row.
- Remove phone numbers from the public title and description.
- "Import selected" saves rows as "draft", never directly as published.
- Save public fields to "listings" and owner details to "listingPrivate".
- Afterwards show: added, updated, skipped and failed, with the reason for each failure.
```

---

## Test before real data

1. Import the 3 sample rows from the template. They should appear as drafts and not on the public site.
2. Publish one. Open the site on another phone without login: it should appear with the right price and locality.
3. Check that no owner name or number is visible there.
4. Sign in to /admin with a different Google account. It must be refused.
5. Import the same file again. It should warn about duplicates.
6. Import 10 real messages and compare each with the original. Then do the rest.
7. Delete the sample rows.
