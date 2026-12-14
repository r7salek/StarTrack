ALTER TABLE startrack.otr_rows
    ADD COLUMN involvement_type varchar(255),
    ADD COLUMN roles text,
    ADD COLUMN role_other varchar(255),
    ADD COLUMN funding_source varchar(255),
    ADD COLUMN funding_source_other varchar(255),
    ADD COLUMN funding_reference varchar(255),
    ADD COLUMN allocated_amount numeric(19,2),
    ADD COLUMN currency varchar(3),
    ADD COLUMN fte numeric(3,2),
    ADD COLUMN involvement_start_date date,
    ADD COLUMN involvement_end_date date;
