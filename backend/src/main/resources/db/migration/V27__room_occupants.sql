create table room_occupant (
    commitment_id uuid not null references room_commitment(id) on delete cascade,
    position integer not null check (position > 0),
    full_name varchar(100) not null check (length(trim(full_name)) > 0),
    primary key (commitment_id,position)
);
