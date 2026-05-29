-- =============================================================================
--  ChatWorld – Supabase Schema v2
--  Run this in the Supabase SQL editor (or via supabase db push) after the
--  base schema (supabase_schema.sql) has already been applied.
-- =============================================================================

-- ─── Helpers ─────────────────────────────────────────────────────────────────
create extension if not exists "uuid-ossp";

-- ─── linked_devices ──────────────────────────────────────────────────────────
-- Tracks every secondary device a user has authorised (up to 5).
create table if not exists linked_devices (
    id             uuid        primary key default uuid_generate_v4(),
    user_id        uuid        not null references auth.users(id) on delete cascade,
    device_id      text        not null,                       -- stable fingerprint
    device_name    text        not null default 'Unknown Device',
    device_type    text        not null default 'android',     -- android | ios | web
    is_active      boolean     not null default true,
    linked_at      timestamptz not null default now(),
    last_seen      timestamptz not null default now(),
    constraint uq_user_device unique (user_id, device_id)
);

-- Only the owning user may read / write their own devices.
alter table linked_devices enable row level security;

create policy "owner_select" on linked_devices
    for select using (auth.uid() = user_id);

create policy "owner_insert" on linked_devices
    for insert with check (auth.uid() = user_id);

create policy "owner_update" on linked_devices
    for update using (auth.uid() = user_id);

create policy "owner_delete" on linked_devices
    for delete using (auth.uid() = user_id);

-- Enforce max 5 devices per user.
create or replace function check_device_limit()
returns trigger language plpgsql as $$
begin
    if (select count(*) from linked_devices where user_id = NEW.user_id and is_active = true) >= 5 then
        raise exception 'Device limit reached (max 5)';
    end if;
    return NEW;
end;
$$;

drop trigger if exists trg_device_limit on linked_devices;
create trigger trg_device_limit
    before insert on linked_devices
    for each row execute function check_device_limit();

-- ─── signup_attempts ─────────────────────────────────────────────────────────
-- Rate-limits guest account creation per device fingerprint (server-side safety net).
create table if not exists signup_attempts (
    id                 uuid        primary key default uuid_generate_v4(),
    device_fingerprint text        not null,
    attempt_time       timestamptz not null default now()
);

-- Allow anonymous (unauthenticated) inserts so guests can be tracked.
alter table signup_attempts enable row level security;

create policy "anon_insert" on signup_attempts
    for insert with check (true);

-- Only service-role can read attempts (server-side check only).
create policy "service_select" on signup_attempts
    for select using (auth.role() = 'service_role');

-- ─── presence ────────────────────────────────────────────────────────────────
-- Kept in the users table (already exists from schema v1).
-- Add last_seen if it was not already there.
alter table users add column if not exists last_seen bigint not null default 0;
alter table users add column if not exists is_online  boolean not null default false;

-- ─── users cleanup trigger ───────────────────────────────────────────────────
-- Cascade-delete user row when auth account is removed.
create or replace function on_auth_user_deleted()
returns trigger language plpgsql security definer as $$
begin
    delete from users         where id = OLD.id;
    delete from linked_devices where user_id = OLD.id;
    return OLD;
end;
$$;

drop trigger if exists trg_auth_user_deleted on auth.users;
create trigger trg_auth_user_deleted
    after delete on auth.users
    for each row execute function on_auth_user_deleted();

-- ─── conversations: ensure thread_id for SMS threads ─────────────────────────
alter table conversations add column if not exists thread_id text;

-- ─── messages: ensure sms_status column ──────────────────────────────────────
alter table messages add column if not exists sms_status text default 'none';
-- sms_status values: none | sending | sent | delivered | failed

-- ─── auto_replies table ──────────────────────────────────────────────────────
create table if not exists auto_replies (
    id          uuid        primary key default uuid_generate_v4(),
    user_id     uuid        not null references auth.users(id) on delete cascade,
    trigger     text        not null,
    response    text        not null,
    is_active   boolean     not null default true,
    created_at  timestamptz not null default now()
);

alter table auto_replies enable row level security;
create policy "owner_all" on auto_replies
    using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ─── blocked_users table ─────────────────────────────────────────────────────
create table if not exists blocked_users (
    id           uuid        primary key default uuid_generate_v4(),
    blocker_id   uuid        not null references auth.users(id) on delete cascade,
    blocked_id   uuid        not null references auth.users(id) on delete cascade,
    blocked_at   timestamptz not null default now(),
    constraint uq_block unique (blocker_id, blocked_id)
);

alter table blocked_users enable row level security;
create policy "blocker_all" on blocked_users
    using (auth.uid() = blocker_id) with check (auth.uid() = blocker_id);

-- ─── scheduled_messages table ────────────────────────────────────────────────
create table if not exists scheduled_messages (
    id              uuid        primary key default uuid_generate_v4(),
    user_id         uuid        not null references auth.users(id) on delete cascade,
    conversation_id text        not null,
    content         text        not null,
    scheduled_at    timestamptz not null,
    sent            boolean     not null default false,
    created_at      timestamptz not null default now()
);

alter table scheduled_messages enable row level security;
create policy "owner_all" on scheduled_messages
    using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ─── Realtime publication ─────────────────────────────────────────────────────
-- Enable realtime for presence-sensitive tables.
begin;
  alter publication supabase_realtime add table users;
  alter publication supabase_realtime add table linked_devices;
exception when others then null;
commit;
