-- Sangeet Task A8: Listen Together Schema & Row Level Security
-- Safe to run idempotently in Supabase SQL Editor.

create extension if not exists pgcrypto;

create table if not exists public.together_sessions (
  code text primary key check (code ~ '^[0-9]{6}$'),
  host_token_hash text not null,
  host_name text not null default 'Host',
  status text not null default 'active' check (status in ('active', 'ended')),
  track_id text,
  track_title text,
  track_artist text,
  track_thumbnail_url text,
  is_playing boolean not null default false,
  position_ms bigint not null default 0,
  seq bigint not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '6 hours')
);

create table if not exists public.together_participants (
  id uuid primary key default gen_random_uuid(),
  session_code text not null references public.together_sessions(code) on delete cascade,
  participant_id text not null,
  guest_token_hash text not null,
  display_name text not null default 'Listener',
  role text not null default 'listener' check (role in ('host', 'co_host', 'listener')),
  joined_at timestamptz not null default now(),
  last_seen_at timestamptz not null default now(),
  unique (session_code, participant_id)
);

create index if not exists idx_together_sessions_status_expires
  on public.together_sessions (status, expires_at);

create index if not exists idx_together_participants_session
  on public.together_participants (session_code);

-- Enable Row Level Security on both tables.
-- All reads/writes go through Vercel /api/together/* using SUPABASE_SERVICE_ROLE_KEY,
-- so host_token_hash and guest_token_hash are never readable by anon/client keys.
alter table public.together_sessions enable row level security;
alter table public.together_participants enable row level security;

revoke all on table public.together_sessions from anon, authenticated;
revoke all on table public.together_participants from anon, authenticated;
