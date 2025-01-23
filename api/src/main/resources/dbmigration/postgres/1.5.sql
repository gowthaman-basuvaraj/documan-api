-- apply alter tables
alter table customer_person add column if not exists phones varchar[] default '{}' not null;
alter table customer_person add column if not exists emails varchar[] default '{}' not null;
