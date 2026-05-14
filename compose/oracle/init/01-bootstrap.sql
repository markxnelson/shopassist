PROMPT ShopAssist Oracle bootstrap initialized.
PROMPT Application schema creation is handled through APP_USER and APP_USER_PASSWORD.

GRANT AQ_USER_ROLE TO shopassist;

BEGIN
    DBMS_AQADM.CREATE_TRANSACTIONAL_EVENT_QUEUE(
        queue_name         => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        multiple_consumers => FALSE
    );
    DBMS_AQADM.START_QUEUE(
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ'
    );
EXCEPTION
    WHEN OTHERS THEN
        IF SQLCODE = -24006 THEN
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
