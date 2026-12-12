INSERT INTO categories (name, description, active)
SELECT 'Home & Living', 'Everyday essentials for your home.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Home & Living');

INSERT INTO categories (name, description, active)
SELECT 'Kitchen', 'Useful pieces for cooking and dining.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Kitchen');

INSERT INTO categories (name, description, active)
SELECT 'Accessories', 'Small details for everyday use.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Accessories');

INSERT INTO categories (name, description, active)
SELECT 'Stationery', 'Tools and supplies for notes, plans, and ideas.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Stationery');

INSERT INTO categories (name, description, active)
SELECT 'Personal Care', 'Everyday personal care essentials.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Personal Care');
