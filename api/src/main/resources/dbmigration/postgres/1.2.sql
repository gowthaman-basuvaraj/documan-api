-- apply alter tables
alter table workflow_instance add column if not exists completed_on timestamp;
alter table workflow_instance add column if not exists blocked_on timestamp;
