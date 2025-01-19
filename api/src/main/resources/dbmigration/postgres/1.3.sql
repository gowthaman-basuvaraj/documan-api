-- apply alter tables
alter table workflow_instance add column if not exists total_steps integer;
alter table workflow_instance add column if not exists current_step integer;
