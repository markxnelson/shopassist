PROMPT Ensuring ShopAssist TxEventQ objects and privileges.

ALTER SESSION SET CONTAINER=FREEPDB1;

GRANT AQ_USER_ROLE TO shopassist;
GRANT EXECUTE ON SYS.DBMS_AQIN TO shopassist;

PROMPT Repairing persisted ShopAssist schema drift.

DECLARE
    table_exists NUMBER;
    status_constraint_exists NUMBER;
BEGIN
    SELECT COUNT(*)
      INTO table_exists
      FROM ALL_TABLES
     WHERE OWNER = 'SHOPASSIST'
       AND TABLE_NAME = 'CUSTOMER_ORDER';

    IF table_exists > 0 THEN
        FOR stale_constraint IN (
            SELECT CONSTRAINT_NAME
              FROM ALL_CONSTRAINTS
             WHERE OWNER = 'SHOPASSIST'
               AND TABLE_NAME = 'CUSTOMER_ORDER'
               AND CONSTRAINT_TYPE = 'C'
               AND UPPER(SEARCH_CONDITION_VC) LIKE '%STATUS%'
               AND UPPER(SEARCH_CONDITION_VC) LIKE '%PROCESSING%'
               AND UPPER(SEARCH_CONDITION_VC) LIKE '%SHIPPED%'
               AND UPPER(SEARCH_CONDITION_VC) LIKE '%DELIVERED%'
               AND UPPER(SEARCH_CONDITION_VC) NOT LIKE '%PREPARING_RETURN%'
        ) LOOP
            EXECUTE IMMEDIATE
                'ALTER TABLE shopassist.customer_order DROP CONSTRAINT '
                || DBMS_ASSERT.SIMPLE_SQL_NAME(stale_constraint.CONSTRAINT_NAME);
        END LOOP;

        SELECT COUNT(*)
          INTO status_constraint_exists
          FROM ALL_CONSTRAINTS
         WHERE OWNER = 'SHOPASSIST'
           AND TABLE_NAME = 'CUSTOMER_ORDER'
           AND CONSTRAINT_TYPE = 'C'
           AND UPPER(SEARCH_CONDITION_VC) LIKE '%STATUS%'
           AND UPPER(SEARCH_CONDITION_VC) LIKE '%PREPARING_RETURN%';

        IF status_constraint_exists = 0 THEN
            EXECUTE IMMEDIATE q'[
                ALTER TABLE shopassist.customer_order
                ADD CONSTRAINT ck_customer_order_status
                CHECK (status IN ('PROCESSING','SHIPPED','DELIVERED','PREPARING_RETURN'))
            ]';
        END IF;
    END IF;
END;
/

BEGIN
    DBMS_AQADM.CREATE_TRANSACTIONAL_EVENT_QUEUE(
        queue_name         => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        multiple_consumers => FALSE
    );
EXCEPTION
    WHEN OTHERS THEN
        IF SQLCODE IN (-24001, -24006) THEN
            NULL;
        ELSE
            RAISE;
        END IF;
END;
/

BEGIN
    DBMS_AQADM.START_QUEUE(
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ'
    );
EXCEPTION
    WHEN OTHERS THEN
        IF SQLCODE IN (-24210, -24211) THEN
            NULL;
        ELSE
            RAISE;
        END IF;
END;
/

BEGIN
    DBMS_AQADM.GRANT_QUEUE_PRIVILEGE(
        privilege  => 'ENQUEUE',
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        grantee    => 'shopassist'
    );
    DBMS_AQADM.GRANT_QUEUE_PRIVILEGE(
        privilege  => 'DEQUEUE',
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        grantee    => 'shopassist'
    );
END;
/
