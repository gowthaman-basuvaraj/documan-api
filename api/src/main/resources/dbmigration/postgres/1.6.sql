-- apply changes
update customer_person set customer_id = '0' where customer_id is null;

update document set customer_id = '0' where customer_id is null;

update workflow_instance set workflow_id = '0' where workflow_id is null;

update workflow_instance set customer_id = '0' where customer_id is null;

update workflow_instance set assigned_to_id = '0' where assigned_to_id is null;
-- apply alter tables
alter table customer_person alter column customer_id set default '0';
alter table customer_person alter column customer_id set not null;
alter table document alter column customer_id set default '0';
alter table document alter column customer_id set not null;
alter table workflow_instance alter column workflow_id set default '0';
alter table workflow_instance alter column workflow_id set not null;
alter table workflow_instance alter column customer_id set default '0';
alter table workflow_instance alter column customer_id set not null;
alter table workflow_instance alter column assigned_to_id set default '0';
alter table workflow_instance alter column assigned_to_id set not null;
alter table workflow_instance add column if not exists next_step integer;
