-- Sprint 7: add declining-balance, units-of-production, and sum-of-years'-digits
-- depreciation methods, and the per-asset inputs/rate fields they need on a line.

ALTER TABLE depreciation.depreciation_run
    DROP CONSTRAINT depreciation_run_method_chk,
    ADD  CONSTRAINT depreciation_run_method_chk
         CHECK (method IN ('STRAIGHT_LINE','DECLINING_BALANCE','UNITS_OF_PRODUCTION','SUM_OF_YEARS_DIGITS'));

ALTER TABLE depreciation.depreciation_line
    ADD COLUMN method               VARCHAR(32),
    ADD COLUMN units_produced       NUMERIC(18,4),
    ADD COLUMN total_expected_units NUMERIC(18,4),
    ADD COLUMN declining_rate       NUMERIC(8,6);

ALTER TABLE depreciation.depreciation_line
    ADD CONSTRAINT depreciation_line_method_chk
        CHECK (method IS NULL OR method IN ('STRAIGHT_LINE','DECLINING_BALANCE','UNITS_OF_PRODUCTION','SUM_OF_YEARS_DIGITS'));

ALTER TABLE depreciation.depreciation_line
    DROP CONSTRAINT depreciation_line_status_chk,
    ADD  CONSTRAINT depreciation_line_status_chk
         CHECK (status IN ('OK','SKIPPED_MISSING_INPUT','FULLY_DEPRECIATED'));
