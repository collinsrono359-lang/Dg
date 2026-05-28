# Supabase Setup Guide for ChatWorld

## 1. Create Project

1. Go to [supabase.com](https://supabase.com) and create a new project
2. Copy your **Project URL** and **anon public** key into `local.properties`:
   ```
   SUPABASE_URL=https://your-project.supabase.co
   SUPABASE_ANON_KEY=eyJ...
   ```

## 2. Run SQL Migrations

Open the **Supabase SQL Editor** and run each block:

### Users Table
```sql
create table if not exists users (
  uid text primary key,
  display_name text not null default '',
  phone_number text not null default '',
  email text not null default '',
  photo_url text not null default '',
  username text not null default '',
  bio text not null default '',
  status text not null default 'Available',
  is_online boolean not null default false,
  last_seen bigint not null default 0,
  is_guest boolean not null default false,
  fcm_token text not null default '',
  blocked_uids text[] not null default '{}',
  created_at bigint not null default extract(epoch from now()) * 1000
);

alter table users enable row level security;

-- Allow users to read anyone, but only write their own record
create policy "Read all users" on users for select using (true);
create policy "Insert own user" on users for insert with check (uid = auth.uid()::text);
create policy "Update own user" on users for update using (uid = auth.uid()::text);
```

### Conversations Table
```sql
create table if not exists conversations (
  id text primary key,
  participant_ids text[] not null default '{}',
  last_message text not null default '',
  last_message_time bigint not null default 0,
  last_message_sender_id text not null default '',
  last_message_type text not null default 'TEXT',
  unread_count integer not null default 0,
  is_group boolean not null default false,
  group_name text not null default '',
  group_photo_url text not null default '',
  group_description text not null default '',
  admin_ids text[] not null default '{}',
  is_pinned boolean not null default false,
  is_muted boolean not null default false,
  is_archived boolean not null default false,
  typing_user_ids text[] not null default '{}',
  updated_at bigint not null default extract(epoch from now()) * 1000
);

alter table conversations enable row level security;
create policy "Participants can read" on conversations for select
  using (auth.uid()::text = any(participant_ids));
create policy "Participants can insert" on conversations for insert
  with check (auth.uid()::text = any(participant_ids));
create policy "Participants can update" on conversations for update
  using (auth.uid()::text = any(participant_ids));
```

### Messages Table
```sql
create table if not exists messages (
  id text primary key,
  conversation_id text not null references conversations(id) on delete cascade,
  sender_id text not null,
  receiver_id text not null default '',
  content text not null default '',
  type text not null default 'TEXT',
  status text not null default 'QUEUED',
  channel text not null default 'INTERNET',
  sim_slot integer not null default 0,
  sim_carrier text not null default '',
  timestamp bigint not null default extract(epoch from now()) * 1000,
  delivered_at bigint not null default 0,
  read_at bigint not null default 0,
  media_url text not null default '',
  file_name text not null default '',
  file_size bigint not null default 0,
  duration integer not null default 0,
  is_starred boolean not null default false,
  is_deleted boolean not null default false,
  is_forwarded boolean not null default false,
  reply_to_id text not null default ''
);

create index if not exists idx_messages_conversation_id on messages(conversation_id);
create index if not exists idx_messages_timestamp on messages(timestamp);

alter table messages enable row level security;
create policy "Conversation participants can read messages" on messages for select
  using (
    exists (
      select 1 from conversations c
      where c.id = conversation_id
      and auth.uid()::text = any(c.participant_ids)
    )
  );
create policy "Sender can insert" on messages for insert
  with check (sender_id = auth.uid()::text);
create policy "Sender can update" on messages for update
  using (sender_id = auth.uid()::text);
```

### Enable Realtime
```sql
-- Enable realtime for all tables
alter publication supabase_realtime add table users;
alter publication supabase_realtime add table conversations;
alter publication supabase_realtime add table messages;
```

### Storage Bucket for Media
```sql
-- In Supabase Dashboard → Storage → Create Bucket: "media"
-- Set it to public (for read) or restrict with policies
insert into storage.buckets (id, name, public) values ('media', 'media', true)
  on conflict do nothing;

create policy "Anyone can read media" on storage.objects for select
  using (bucket_id = 'media');
create policy "Authenticated can upload" on storage.objects for insert
  with check (bucket_id = 'media' and auth.role() = 'authenticated');
```

## 3. Google Sign-In Setup

1. Go to [Google Cloud Console](https://console.cloud.google.com)
2. Create a project → APIs & Services → Credentials
3. Create OAuth 2.0 Client ID (type: Web Application for Supabase, type: Android for the app)
4. Copy the **Web Client ID** (ending in `.apps.googleusercontent.com`) to `local.properties`:
   ```
   GOOGLE_WEB_CLIENT_ID=xxxx.apps.googleusercontent.com
   ```
5. In Supabase Dashboard → Authentication → Providers → Google:
   - Enable Google provider
   - Paste the Web Client ID and Client Secret

## 4. Build & Run

```bash
./gradlew assembleDebug
```

## 5. AI Auto Reply

In the app, go to **Settings → AI Auto Reply** and:
1. Select a provider (OpenAI / Groq / OpenRouter / Anthropic / DeepSeek / Gemini)
2. Tap "Get Key" to get your API key
3. Paste it and tap "Save" (key is encrypted on-device, never sent to any server)
4. Optionally test the key
5. Enable the toggle
6. Optionally customize the training prompt / persona
