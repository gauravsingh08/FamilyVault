INSERT INTO roles (name, description)
SELECT 'VIEWER', 'View-only family member (cannot add or edit credentials)'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'VIEWER');
