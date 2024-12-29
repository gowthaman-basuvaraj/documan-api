-- drop dependencies
alter table if exists users drop constraint if exists fk_users_tenant_id;
