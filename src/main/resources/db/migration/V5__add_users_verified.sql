ALTER TABLE users ADD COLUMN verified BOOLEAN NOT NULL DEFAULT FALSE AFTER email;

-- 기존 회원은 두 가지 필수 약관에 대한 동의 이력이 모두 있어야 완료로 처리한다.
UPDATE users u
SET verified = TRUE
WHERE EXISTS (
    SELECT 1 FROM user_agreements a
    WHERE a.user_id = u.id AND a.agreement_type = 'TERMS_OF_SERVICE'
) AND EXISTS (
    SELECT 1 FROM user_agreements a
    WHERE a.user_id = u.id AND a.agreement_type = 'PRIVACY_CONSENT'
);
