-- =====================================================================
--  DataShelf - sample data (5 users, 24 datasets, reviews, downloads)
--  Loaded automatically on the first start (see SampleDataLoader), which then
--  profiles the 24 sample CSVs with the real profiling engine.
--
--  Logins:
--    admin  / Admin@123   (ADMIN)
--    asha   / Member@123  (MEMBER)
--    ravi   / Member@123  (MEMBER)
--    meera  / Member@123  (MEMBER)
--    karthik/ Member@123  (MEMBER)
-- =====================================================================

INSERT INTO users (id, username, email, password_hash, role, created_at) VALUES
(1, 'admin',   'admin@datashelf.local',   '$2a$10$OZE0t6UWjEIQ6Z16XUQxEerTdpqXWCL4mrRknuFqM6YfcHNLfyjHK', 'ADMIN',  DATE_SUB(NOW(), INTERVAL 120 DAY)),
(2, 'asha',    'asha@datashelf.local',    '$2a$10$ye.A4Fsm0s7PEAQcyr0T../tfp01X/tNOna00f0Yfp/qXhYhKYDIS', 'MEMBER', DATE_SUB(NOW(), INTERVAL 115 DAY)),
(3, 'ravi',    'ravi@datashelf.local',    '$2a$10$ye.A4Fsm0s7PEAQcyr0T../tfp01X/tNOna00f0Yfp/qXhYhKYDIS', 'MEMBER', DATE_SUB(NOW(), INTERVAL 110 DAY)),
(4, 'meera',   'meera@datashelf.local',   '$2a$10$ye.A4Fsm0s7PEAQcyr0T../tfp01X/tNOna00f0Yfp/qXhYhKYDIS', 'MEMBER', DATE_SUB(NOW(), INTERVAL 100 DAY)),
(5, 'karthik', 'karthik@datashelf.local', '$2a$10$ye.A4Fsm0s7PEAQcyr0T../tfp01X/tNOna00f0Yfp/qXhYhKYDIS', 'MEMBER', DATE_SUB(NOW(), INTERVAL 95 DAY));

-- One demo API key for asha, so the X-API-Key flow can be tried immediately.
INSERT INTO api_keys (id, user_id, api_key, created_at, last_used_at) VALUES
(1, 2, 'ds_demo0000000000000000000000000000000000000000000000', DATE_SUB(NOW(), INTERVAL 60 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY));

INSERT INTO categories (id, name, description) VALUES
(1, 'Analytics',     'Datasets for dashboards, statistics and data science practice.'),
(2, 'Education',     'Student marks, attendance and academic records.'),
(3, 'Finance',       'Salaries, compensation and financial performance.'),
(4, 'Health',        'Public health and fitness related datasets.'),
(5, 'Environment',   'Weather, climate and air quality observations.'),
(6, 'Retail',        'Orders, products, pricing and sales performance.'),
(7, 'Transport',     'Traffic, routes and travel times.'),
(8, 'Entertainment', 'Movies, ratings and streaming catalogues.');

INSERT INTO tags (id, name) VALUES
(1, 'csv'), (2, 'sample'), (3, 'educational'), (4, 'open-data'), (5, 'india'),
(6, 'time-series'), (7, 'sales'), (8, 'finance'), (9, 'temperature'), (10, 'climate'),
(11, 'ratings'), (12, 'entertainment'), (13, 'hr'), (14, 'library'), (15, 'students'),
(16, 'business'), (17, 'practice'), (18, 'archived');

INSERT INTO datasets (id, owner_id, category_id, title, description, license, source, status, rejection_reason, created_at) VALUES
(1,  2, 2, 'Student Marks 2024', 'Subject-wise marks, grades and attendance for a first year class.', 'CC BY 4.0', 'College records', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(2,  4, 2, 'Student Attendance Report', 'Attendance percentages and pass status for 24 students.', 'CC BY 4.0', 'Class register', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 8 DAY)),
(3,  3, 5, 'City Temperatures June 2024', 'Daily minimum and maximum temperatures for eight Indian cities.', 'CC0 1.0', 'Weather station export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 12 DAY)),
(4,  5, 5, 'India Weather Snapshot', 'Two weeks of temperature and rainfall readings.', 'CC BY 4.0', 'Weather station export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 19 DAY)),
(5,  2, 6, 'Product Sales July', 'Order level sales with units, price and discount.', 'CC BY 4.0', 'Point of sale export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 24 DAY)),
(6,  5, 6, 'Retail Orders Sample', 'Small order table used for dashboard practice.', 'CC BY 4.0', 'Point of sale export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 27 DAY)),
(7,  4, 8, 'Movie Ratings Database', 'Movie metadata with IMDb style ratings and vote counts.', 'CC0 1.0', 'Public movie catalogue', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 31 DAY)),
(8,  2, 8, 'Cinema Genre Ratings', 'Genre, runtime and rating of popular titles.', 'CC BY 4.0', 'Public movie catalogue', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 36 DAY)),
(9,  3, 3, 'Employee Salaries India', 'Department-wise salaries and experience for 24 employees.', 'CC BY 4.0', 'HR export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 41 DAY)),
(10, 2, 3, 'HR Compensation Snapshot', 'Anonymised compensation table for salary benchmarking.', 'CC BY 4.0', 'HR export', 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 45 DAY)),
(11, 5, 2, 'Library Loans Log', 'Book loans with due dates, returns and fines.', 'CC0 1.0', 'Library system export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 50 DAY)),
(12, 4, 2, 'Library Fine Analysis', 'Loan records used to study overdue fines.', 'CC0 1.0', 'Library system export', 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 55 DAY)),
(13, 2, 2, 'Student Marks 2023 Archive', 'Last year marks table kept for comparison.', 'CC BY 4.0', 'College records', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 58 DAY)),
(14, 3, 5, 'City Temperatures 2023', 'Previous year temperature readings by city.', 'CC0 1.0', 'Weather station export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 62 DAY)),
(15, 5, 6, 'Sales by Category', 'Revenue grouped by product category with discounts.', 'CC BY 4.0', 'Point of sale export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 66 DAY)),
(16, 4, 8, 'Movie Votes Summary', 'Vote counts for a shortlist of films.', 'CC0 1.0', 'Unknown source', 'REJECTED', 'The file did not look like a movie catalogue and had no license information.', DATE_SUB(NOW(), INTERVAL 70 DAY)),
(17, 3, 3, 'Salary Bands by Department', 'Salary distribution across departments.', 'CC BY 4.0', 'HR export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 74 DAY)),
(18, 2, 2, 'Loan Returns May', 'May loans with return dates and fines.', 'CC0 1.0', 'Library system export', 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 78 DAY)),
(19, 5, 2, 'Student Marks Practice Set', 'A tiny marks table for practising group by queries.', 'CC BY 4.0', 'Practice set', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 81 DAY)),
(20, 4, 5, 'Weather by City', 'City weather readings with rainfall totals.', 'CC0 1.0', 'Weather station export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 84 DAY)),
(21, 3, 6, 'Product Revenue Tracker', 'Order revenue with discounts for July.', 'CC BY 4.0', 'Point of sale export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 87 DAY)),
(22, 5, 8, 'Cinema Ratings 2024', 'Ratings for recent releases with genre labels.', 'CC0 1.0', 'Public movie catalogue', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 90 DAY)),
(23, 2, 3, 'Engineering Salaries', 'Engineering roles with experience and salary.', 'CC BY 4.0', 'HR export', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 93 DAY)),
(24, 3, 2, 'Overdue Loans Sample', 'Overdue library loans with fine amounts.', 'CC0 1.0', 'Library system export', 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 97 DAY));

-- File records: the loader replaces path, size, checksum and stored name with real values.
INSERT INTO dataset_files (dataset_id, original_filename, stored_filename, file_path, file_size, checksum_sha256, created_at) VALUES
(1,  'student_marks.csv',      'pending.csv', 'sample-datasets/student_marks.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(2,  'student_marks.csv',      'pending.csv', 'sample-datasets/student_marks.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(3,  'city_temperatures.csv',  'pending.csv', 'sample-datasets/city_temperatures.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(4,  'city_temperatures.csv',  'pending.csv', 'sample-datasets/city_temperatures.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 19 DAY)),
(5,  'product_sales.csv',      'pending.csv', 'sample-datasets/product_sales.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 24 DAY)),
(6,  'product_sales.csv',      'pending.csv', 'sample-datasets/product_sales.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 27 DAY)),
(7,  'movie_ratings.csv',      'pending.csv', 'sample-datasets/movie_ratings.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 31 DAY)),
(8,  'movie_ratings.csv',      'pending.csv', 'sample-datasets/movie_ratings.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 36 DAY)),
(9,  'employee_salaries.csv',  'pending.csv', 'sample-datasets/employee_salaries.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 41 DAY)),
(10, 'employee_salaries.csv',  'pending.csv', 'sample-datasets/employee_salaries.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 45 DAY)),
(11, 'library_loans.csv',      'pending.csv', 'sample-datasets/library_loans.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 50 DAY)),
(12, 'library_loans.csv',      'pending.csv', 'sample-datasets/library_loans.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 55 DAY)),
(13, 'student_marks.csv',      'pending.csv', 'sample-datasets/student_marks.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 58 DAY)),
(14, 'city_temperatures.csv',  'pending.csv', 'sample-datasets/city_temperatures.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 62 DAY)),
(15, 'product_sales.csv',      'pending.csv', 'sample-datasets/product_sales.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 66 DAY)),
(16, 'movie_ratings.csv',      'pending.csv', 'sample-datasets/movie_ratings.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 70 DAY)),
(17, 'employee_salaries.csv',  'pending.csv', 'sample-datasets/employee_salaries.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 74 DAY)),
(18, 'library_loans.csv',      'pending.csv', 'sample-datasets/library_loans.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 78 DAY)),
(19, 'student_marks.csv',      'pending.csv', 'sample-datasets/student_marks.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 81 DAY)),
(20, 'city_temperatures.csv',  'pending.csv', 'sample-datasets/city_temperatures.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 84 DAY)),
(21, 'product_sales.csv',      'pending.csv', 'sample-datasets/product_sales.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 87 DAY)),
(22, 'movie_ratings.csv',      'pending.csv', 'sample-datasets/movie_ratings.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 90 DAY)),
(23, 'employee_salaries.csv',  'pending.csv', 'sample-datasets/employee_salaries.csv',  0, 'pending', DATE_SUB(NOW(), INTERVAL 93 DAY)),
(24, 'library_loans.csv',      'pending.csv', 'sample-datasets/library_loans.csv',      0, 'pending', DATE_SUB(NOW(), INTERVAL 97 DAY));

INSERT INTO dataset_tags (dataset_id, tag_id) VALUES
(1, 1), (1, 3), (1, 15), (2, 1), (2, 3), (2, 15), (3, 6), (3, 9), (3, 10),
(4, 5), (4, 9), (4, 10), (5, 7), (5, 16), (6, 7), (6, 2), (7, 11), (7, 12),
(8, 11), (8, 12), (9, 8), (9, 13), (10, 8), (10, 13), (11, 3), (11, 14), (12, 14),
(13, 3), (13, 15), (13, 18), (14, 9), (14, 18), (15, 7), (15, 16), (16, 11), (16, 12),
(17, 8), (17, 13), (18, 14), (18, 2), (19, 3), (19, 17), (20, 5), (20, 9), (21, 7),
(21, 16), (22, 11), (22, 12), (23, 8), (23, 13), (24, 14), (24, 18);

INSERT INTO reviews (dataset_id, user_id, rating, review_text, created_at) VALUES
(1, 3, 5, 'Exactly what I needed for the SQL practice class. Clean columns.', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(1, 4, 4, 'Useful marks table, the few blank marks make it realistic.', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(1, 5, 5, 'Small enough to explain in a viva and complete enough to query.', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 2, 4, 'Good attendance sample, the duplicate row is easy to demonstrate.', DATE_SUB(NOW(), INTERVAL 6 DAY)),
(2, 3, 3, 'Fine for practice but the grade column has mixed values.', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(3, 2, 5, 'The temperature series is perfect for a Chart.js line chart.', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(3, 4, 4, 'Nice completeness, only one rainfall value is missing.', DATE_SUB(NOW(), INTERVAL 9 DAY)),
(3, 5, 5, 'Great for teaching min, max and mean in one column.', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(4, 2, 4, 'Works well with the weather chart in the analytics page.', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(5, 3, 5, 'The revenue column is ideal for a group by category demo.', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(5, 4, 4, 'Good size, quick to profile and clean to import.', DATE_SUB(NOW(), INTERVAL 18 DAY)),
(5, 5, 4, 'Used it for a pandas notebook, downloaded instantly.', DATE_SUB(NOW(), INTERVAL 16 DAY)),
(6, 2, 3, 'Very small sample, fine for a first look.', DATE_SUB(NOW(), INTERVAL 22 DAY)),
(7, 2, 4, 'Movie ratings are handy for teaching averages.', DATE_SUB(NOW(), INTERVAL 27 DAY)),
(7, 3, 5, 'The year and votes columns detect correctly.', DATE_SUB(NOW(), INTERVAL 25 DAY)),
(7, 5, 4, 'Perfect for a scatter chart of votes against rating.', DATE_SUB(NOW(), INTERVAL 24 DAY)),
(8, 3, 4, 'Genre detection works, nice runtime outliers.', DATE_SUB(NOW(), INTERVAL 30 DAY)),
(9, 2, 5, 'Salaries by department, exactly the finance example I wanted.', DATE_SUB(NOW(), INTERVAL 35 DAY)),
(9, 4, 4, 'The missing salary value is a good null count example.', DATE_SUB(NOW(), INTERVAL 33 DAY)),
(9, 5, 5, 'Great table for practising joins with departments.', DATE_SUB(NOW(), INTERVAL 32 DAY)),
(11, 2, 4, 'Loan dates detect as DATE which is impressive.', DATE_SUB(NOW(), INTERVAL 44 DAY)),
(11, 3, 4, 'Fine values are useful for a small regression exercise.', DATE_SUB(NOW(), INTERVAL 43 DAY)),
(13, 3, 3, 'Same as the 2024 set but without the missing marks.', DATE_SUB(NOW(), INTERVAL 52 DAY)),
(14, 4, 4, 'Good for comparing 2023 and 2024 temperatures.', DATE_SUB(NOW(), INTERVAL 56 DAY)),
(15, 2, 4, 'The discount column detects as decimal, as expected.', DATE_SUB(NOW(), INTERVAL 60 DAY)),
(17, 2, 4, 'Salary bands are clean and well labelled.', DATE_SUB(NOW(), INTERVAL 68 DAY)),
(19, 2, 3, 'Tiny practice set, nothing special but correct.', DATE_SUB(NOW(), INTERVAL 75 DAY)),
(20, 3, 4, 'Rainfall and temperature pair nicely in one chart.', DATE_SUB(NOW(), INTERVAL 78 DAY)),
(21, 4, 5, 'Best revenue sample I found here so far.', DATE_SUB(NOW(), INTERVAL 80 DAY)),
(22, 2, 4, 'Ratings are consistent and the genre categories are clear.', DATE_SUB(NOW(), INTERVAL 85 DAY)),
(23, 3, 5, 'Clean engineering salary table, useful for percentile work.', DATE_SUB(NOW(), INTERVAL 88 DAY)),
(23, 5, 4, 'Good department split, the empty salary is deliberate.', DATE_SUB(NOW(), INTERVAL 86 DAY));

INSERT INTO bookmarks (user_id, dataset_id, created_at) VALUES
(2, 3, DATE_SUB(NOW(), INTERVAL 9 DAY)),
(2, 7, DATE_SUB(NOW(), INTERVAL 25 DAY)),
(2, 9, DATE_SUB(NOW(), INTERVAL 34 DAY)),
(3, 1, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, 5, DATE_SUB(NOW(), INTERVAL 19 DAY)),
(3, 21, DATE_SUB(NOW(), INTERVAL 79 DAY)),
(4, 3, DATE_SUB(NOW(), INTERVAL 8 DAY)),
(4, 11, DATE_SUB(NOW(), INTERVAL 42 DAY)),
(4, 23, DATE_SUB(NOW(), INTERVAL 87 DAY)),
(5, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(5, 5, DATE_SUB(NOW(), INTERVAL 15 DAY)),
(5, 22, DATE_SUB(NOW(), INTERVAL 84 DAY));

-- Eight weeks of download history (the charts and counters are built from these rows).
INSERT INTO downloads (dataset_id, user_id, api_key_id, client_ip, downloaded_at) VALUES
(3, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 55 DAY)),
(5, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 54 DAY)),
(1, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 53 DAY)),
(9, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 52 DAY)),
(3, NULL, 1, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 50 DAY)),
(7, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 49 DAY)),
(5, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 48 DAY)),
(11, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 47 DAY)),
(3, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 45 DAY)),
(9, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 44 DAY)),
(1, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 43 DAY)),
(15, NULL, 1, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 42 DAY)),
(21, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 41 DAY)),
(3, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 40 DAY)),
(5, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 39 DAY)),
(23, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 38 DAY)),
(9, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 37 DAY)),
(7, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 36 DAY)),
(3, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 35 DAY)),
(1, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 34 DAY)),
(5, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 33 DAY)),
(21, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 32 DAY)),
(15, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 31 DAY)),
(3, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 30 DAY)),
(9, NULL, 1, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 29 DAY)),
(11, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 28 DAY)),
(5, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 27 DAY)),
(23, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 26 DAY)),
(3, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 25 DAY)),
(7, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 24 DAY)),
(21, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 23 DAY)),
(1, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 22 DAY)),
(9, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 21 DAY)),
(5, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(3, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 19 DAY)),
(15, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 18 DAY)),
(7, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 17 DAY)),
(22, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 16 DAY)),
(23, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(3, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 14 DAY)),
(5, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 13 DAY)),
(21, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(1, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 11 DAY)),
(9, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(3, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 9 DAY)),
(7, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(5, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(23, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 7 DAY)),
(3, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 6 DAY)),
(1, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(21, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(9, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(5, 4, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, NULL, 1, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(7, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(15, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(5, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(1, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(9, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(22, 3, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 0 DAY)),
(21, 2, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 0 DAY)),
(5, 5, NULL, '127.0.0.1', DATE_SUB(NOW(), INTERVAL 0 DAY));
