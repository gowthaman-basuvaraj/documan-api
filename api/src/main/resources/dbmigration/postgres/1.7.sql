-- apply alter tables
alter table workflow_instance add column if not exists last_action varchar(4);
-- apply post alter
alter table workflow_instance add constraint ck_workflow_instance_last_action check ( last_action in ('SAVE','NEXT'));
