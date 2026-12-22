-- Sangeet Task A8 Expansion: Co-Host Playback Control Migration
-- Run this once in Supabase Dashboard -> SQL Editor for existing A8 databases.

alter table public.together_participants
  drop constraint if exists together_participants_role_check;

alter table public.together_participants
  add constraint together_participants_role_check
  check (role in ('host', 'co_host', 'listener'));
