-- Partial indexes also protect NULL organization/branch namespaces on PostgreSQL 14.
CREATE UNIQUE INDEX uq_numbering_org_branch ON numbering_sequences(sequence_type, organization_id, branch_id)
    WHERE organization_id IS NOT NULL AND branch_id IS NOT NULL;
CREATE UNIQUE INDEX uq_numbering_org ON numbering_sequences(sequence_type, organization_id)
    WHERE organization_id IS NOT NULL AND branch_id IS NULL;
CREATE UNIQUE INDEX uq_numbering_branch ON numbering_sequences(sequence_type, branch_id)
    WHERE organization_id IS NULL AND branch_id IS NOT NULL;
CREATE UNIQUE INDEX uq_numbering_global ON numbering_sequences(sequence_type)
    WHERE organization_id IS NULL AND branch_id IS NULL;
