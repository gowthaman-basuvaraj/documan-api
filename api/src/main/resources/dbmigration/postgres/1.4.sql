-- apply alter tables
alter table workflow_instance add column if not exists started_on timestamp;
