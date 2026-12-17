CREATE TABLE quote_calculation_failures
(
    site_evaluation_id INTEGER PRIMARY KEY,
    failure_code       VARCHAR(50)  NOT NULL,
    message            VARCHAR(500) NOT NULL,
    failed_at          TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_quote_calculation_failures_site_evaluation
        FOREIGN KEY (site_evaluation_id)
            REFERENCES site_evaluations (id)
            ON DELETE CASCADE
);
