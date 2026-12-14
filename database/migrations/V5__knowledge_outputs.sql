ALTER TABLE startrack.output_rows
    ADD COLUMN output_type varchar(255),
    ADD COLUMN title text,
    ADD COLUMN reference varchar(255),
    ADD COLUMN output_date date,
    ADD COLUMN link text,
    ADD COLUMN organisation varchar(255),
    ADD COLUMN status varchar(255),
    ADD COLUMN scope varchar(255),
    ADD COLUMN amount numeric(19,2),
    ADD COLUMN currency varchar(3);
