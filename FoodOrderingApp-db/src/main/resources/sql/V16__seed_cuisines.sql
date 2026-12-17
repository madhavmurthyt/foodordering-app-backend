-- V16: Seed cuisine categories (only insert if not already present)
-- Uses gen_random_uuid() available in PostgreSQL 13+

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Indian'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'indian');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Chinese'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'chinese');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Italian'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'italian');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Mexican'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'mexican');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Thai'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'thai');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Japanese'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'japanese');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'American'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'american');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Mediterranean'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'mediterranean');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Korean'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'korean');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Vietnamese'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'vietnamese');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'Middle Eastern'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'middle eastern');

INSERT INTO category (uuid, category_name)
SELECT gen_random_uuid()::text, 'French'
WHERE NOT EXISTS (SELECT 1 FROM category WHERE LOWER(category_name) = 'french');
