-- drop dependencies
alter table workflow_instance drop constraint if exists ck_workflow_instance_last_action;
-- apply post alter
alter table workflow_instance add constraint ck_workflow_instance_last_action check ( last_action in ('SAVE','NEXT','BACK'));
