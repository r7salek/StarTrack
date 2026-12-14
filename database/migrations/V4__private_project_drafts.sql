CREATE TABLE startrack.project_draft (
    id uuid PRIMARY KEY,
    owner_id bigint NOT NULL REFERENCES startrack."user"(id),
    revision bigint NOT NULL CHECK (revision > 0),
    schema_version integer NOT NULL CHECK (schema_version = 1),
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object'),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    published_project_id uuid REFERENCES startrack.project(id),
    publish_operation_id uuid,
    CONSTRAINT complete_draft_publication_receipt CHECK (
        (published_project_id IS NULL AND publish_operation_id IS NULL)
        OR (published_project_id IS NOT NULL AND publish_operation_id IS NOT NULL)
    )
);

CREATE INDEX project_draft_owner_active ON startrack.project_draft(owner_id, updated_at DESC)
    WHERE published_project_id IS NULL;
