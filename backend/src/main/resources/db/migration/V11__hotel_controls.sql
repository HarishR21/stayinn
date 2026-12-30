-- Shared eligibility for discovery, new sales and public media only.
-- Existing commitments must remain reachable even when a hotel is suspended.
CREATE VIEW sellable_hotel AS
SELECT h.id, h.city_id, h.owner_id
FROM hotel h
JOIN account a ON a.id=h.owner_id
JOIN partner_profile p ON p.account_id=a.id
JOIN city c ON c.id=h.city_id
WHERE h.status='APPROVED' AND a.status='ACTIVE' AND a.role='PARTNER'
  AND p.review_status='APPROVED' AND c.active;

CREATE INDEX hotel_owner_status ON hotel(owner_id,status,id);
CREATE INDEX hotel_decision ON hotel_history(hotel_id,version DESC) WHERE action <> 'HOTEL_EDITED';
