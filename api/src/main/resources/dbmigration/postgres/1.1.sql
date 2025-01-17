-- apply alter tables
alter table workflow_instance add column if not exists customer_id bigint;
alter table workflow_instance add column if not exists assigned_to_id bigint;
-- foreign keys and indices
create index ix_workflow_instance_customer_id on workflow_instance (customer_id);
alter table workflow_instance add constraint fk_workflow_instance_customer_id foreign key (customer_id) references customer (id) on delete restrict on update restrict;

create index ix_workflow_instance_assigned_to_id on workflow_instance (assigned_to_id);
alter table workflow_instance add constraint fk_workflow_instance_assigned_to_id foreign key (assigned_to_id) references users (id) on delete restrict on update restrict;

