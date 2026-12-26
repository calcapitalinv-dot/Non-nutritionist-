# Plate

Plate is a native Android nutrition tracker built with Kotlin and Jetpack Compose.

## Features

- Search 70+ built-in common and Kenyan foods
- Search packaged foods through Open Food Facts
- Log foods for the current day
- Export today's food log, nutrients, and profile context to CSV on the device
- Persist the profile, conditions and today's log on the device
- Estimate BMI, daily energy needs and nutrient targets
- Calculate under-five WHO weight-for-length/height, height-for-age and weight-for-age Z-scores
- Browse common disorders from searchable dropdowns, with links to Wikipedia references
- Flag foods for the health conditions with supported nutrition rules
- Compare today's intake with approximate nutrient guidelines
- Search and select a partial, head-to-toe reference list of clinical signs
- Save clinical-sign assessment sessions on the device

## Run with Android Studio

1. Install Android Studio and the Android 14 (API 34) SDK.
2. Open this repository folder.
3. Let Gradle sync.
4. Run the `app` configuration on an Android 8.0 (API 26+) phone or emulator.

No API key is required for Open Food Facts search. Internet access is required for online search.

## Clinical signs reference

The clinical-sign browser includes 54 signs across 15 body areas. Signs and nutrient associations
are educational references only; they are not diagnostic, and selecting signs saves an assessment
locally on the device. Existing installations migrate their local reference database to add the
complete dataset without deleting saved assessment history. This assessment feature does not upload
selections to Supabase.

## Child growth Z-scores

The child growth calculator is separate from the adult BMI profile and uses the WHO Child Growth
Standards reference LMS tables for weight-for-age, length/height-for-age, weight-for-length and
weight-for-height. It reports W/H, H/A and W/A for children aged 0 to under 60 months. Entered age
in months is converted to WHO reference days at 30.4375 days per month and rounded to the nearest
day; divide an exact age in days by 30.4375 before entering it. The calculator applies the WHO
0.7 cm length/height measurement-position adjustment and displays W/H only when the standardized
measurement is within the reference table's range.

The reference tables are sourced from the World Health Organization's
[Anthro repository](https://github.com/WorldHealthOrganization/anthro/tree/master/data-raw/growthstandards),
which identifies them as WHO Child Growth Standards. Child measurements are used only in the
calculator and are not saved or sent to Supabase. Z-scores are screening references, not diagnoses.

## Disorder reference and health-condition selectors

The health-conditions and clinical-sign screens provide searchable dropdowns for a curated list of
common disorders. Each entry links to its Wikipedia article for general information; opening a link
requires an internet connection. The app does not download or reproduce article text. In the
health-conditions selector, the existing rules for diabetes/prediabetes, high blood pressure,
heart disease/high cholesterol, chronic kidney disease, iron-deficiency anaemia, osteoporosis and
overweight/obesity affect food alerts and targets. Other entries are saved as health context but do
not trigger disease-specific nutrition advice. The clinical-sign selector is an encyclopedia
reference only and does not associate a selected disorder with signs or make a diagnosis.

## Exporting data

Tap **Export data** below today's food log to save a CSV file through Android's document picker.
The export contains the current day's foods and nutrient amounts, plus saved profile fields and
selected health conditions. Choose where to save or share the file; it is not uploaded by the app.
The CSV may include sensitive health information, so store it securely.

## Optional Supabase data collection

The app only submits data after the user checks the consent box and taps **Submit today's data**.
It sends categorical and numeric profile details, selected health conditions, each logged food's
nutrients, daily nutrient totals, and guideline comparisons to `app_submissions`. Users have no
read access through the app; view submitted rows in your Supabase dashboard while signed in as the
project owner. The table stores sensitive health-related information, so collect it only with
clear user consent.

In Supabase, create the `app_submissions` table in **SQL Editor** with:

```sql
create table if not exists public.app_submissions (
  id bigint generated always as identity primary key,
  created_at timestamptz not null default now(),
  age integer check (age is null or age between 19 and 100),
  conditions text[] not null default '{}',
  profile jsonb,
  daily_totals jsonb not null default '{}'::jsonb,
  targets jsonb not null default '[]'::jsonb,
  food_log jsonb not null default '[]'::jsonb
);

alter table public.app_submissions
  add column if not exists consent boolean not null default false,
  add column if not exists age integer,
  add column if not exists conditions text[] not null default '{}',
  add column if not exists profile jsonb,
  add column if not exists daily_totals jsonb not null default '{}'::jsonb,
  add column if not exists targets jsonb not null default '[]'::jsonb,
  add column if not exists food_log jsonb not null default '[]'::jsonb;

alter table public.app_submissions enable row level security;

drop policy if exists "App users can submit with consent" on public.app_submissions;
create policy "App users can submit with consent"
on public.app_submissions
for insert
to anon, authenticated
with check (consent = true);
```

Do not add a `SELECT` policy for app users. The project URL is configured as
`https://eusvjhxxpopsgrmjjuya.supabase.co`. Add your **publishable key** (or legacy anon key) for
local builds in the repository's ignored `local.properties`:

```properties
SUPABASE_ANON_KEY=your-public-anon-or-publishable-key
```

For GitHub Actions APK builds, add a repository **Actions secret** named `SUPABASE_ANON_KEY`.
Never use a Supabase `service_role` or secret key in the Android app. Public submissions can be
spammed; add server-side validation and abuse protection before a public launch.

## Build an APK with GitHub Actions

Push the repository to GitHub or run the **Build APK** workflow from the Actions tab. Download the
`plate-debug-apk` artifact and install `app-debug.apk` on an Android phone.

## Project structure

- `app/src/main/java/com/example/plate/` - Compose UI and Kotlin models
- `app/src/main/assets/foods.json` - built-in food database
- `app/src/main/res/` - app resources and launcher icon
- `.github/workflows/build-apk.yml` - debug APK build workflow

## Nutrition and privacy

Nutrition values are approximate. Targets are general screening information for adults and are not
medical advice. The app stores profile and food-log data locally with Android SharedPreferences.
Online food searches are sent to Open Food Facts.
