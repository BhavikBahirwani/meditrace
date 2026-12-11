-- =====================================================================
--  MediTrace - demo data (run AFTER schema.sql)
--  All three demo accounts use the password:  demo1234
--  (hashes generated with: java -cp target/classes com.meditrace.util.PasswordUtil demo1234)
--
--  Customer reports (Report fake) reference scans by id: scan 3 and scan 6 below.
--
--  NOTE: no rows are inserted into `blocks` here. When the web app starts, the
--  AppContextListener creates the genesis block and the Miner thread seals every
--  transaction below into a real, proof-of-work block.
-- =====================================================================

USE meditrace;

-- ---------------------------------------------------------------- users
INSERT INTO users (user_id, username, email, password_hash, full_name, role, company, city, license_no, created_at) VALUES
(1, 'xyzpharma', 'qa@xyzpharma.in',
 'pbkdf2_sha512$210000$9laocvfYMDMQHkJp5C6XHQ==$QTf2ZheFM4jv1to3vwVhN77mFr28Jx4kvtbNXw3PunA93iysCaVUIHT+iLmcUobfjd9tOkTZYCumog9ZQp5+0A==',
 'Rajesh Kumar', 'MANUFACTURER', 'XYZ Pharma Pvt. Ltd.', 'Baddi', 'MNB/05/312', '2026-06-01 10:00:00'),
(2, 'abcdist', 'orders@abcdistributors.in',
 'pbkdf2_sha512$210000$tlBGUQBa5lZOoeHEdE4khg==$EJPItzFgbC6mvIcOoxgHWf2AyEkLo/pIWnn4Jwn9V/QMCtbmB0s8l/8+zGMHIAiBENxwJJIdWtwL0Amv/8cimQ==',
 'Neha Gupta', 'DISTRIBUTOR', 'ABC Distributors', 'Delhi', 'DL-WLF20B-1187', '2026-06-03 11:30:00'),
(3, 'sharmamed', 'sharmamedicals.gzb@gmail.com',
 'pbkdf2_sha512$210000$VWgDYwcNcNqPdvG1wAYVeA==$/cw2Myt5hTtrRd5ZiJHkJ9YYoVqFQihYUHU3jEV1yPJdqhJILCZDTihMKFJQOZp3XYBvBMQDOKmvVg31HRItTg==',
 'Amit Sharma', 'PHARMACY', 'Sharma Medicals', 'Ghaziabad', 'UP-GZB-RLF20-4471', '2026-06-05 09:15:00');

-- ---------------------------------------------------------------- batches
INSERT INTO batches (batch_id, batch_no, medicine_name, strength, dosage_form, manufacturer_id, mfg_date, expiry_date, mrp, pack_count, created_at) VALUES
(1, 'B1023', 'Paracetamol',  '500 mg', 'Tablet',  1, '2026-07-01', '2028-06-30', 25.00, 12, '2026-07-02 09:00:00'),
(2, 'B1024', 'Amoxicillin',  '250 mg', 'Capsule', 1, '2026-08-10', '2028-07-31', 68.50,  8, '2026-08-11 10:20:00'),
(3, 'B1025', 'Cetirizine',   '10 mg',  'Tablet',  1, '2026-09-20', '2028-08-31', 18.00,  6, '2026-09-21 15:45:00'),
(4, 'B0991', 'Pantoprazole', '40 mg',  'Tablet',  1, '2026-03-05', '2028-02-29', 92.00,  6, '2026-03-06 12:00:00');

-- ---------------------------------------------------------------- packs
-- B1023 Paracetamol: reached Sharma Medicals; two packs already sold in Ghaziabad.
INSERT INTO packs (pack_code, batch_id, status, current_holder_id, sold_city, sold_at, created_at) VALUES
('MT-B1023-7F3A9C', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-2D81E4', 1, 'SOLD',     3, 'Ghaziabad', '2026-10-02 18:40:00', '2026-07-02 09:00:00'),
('MT-B1023-9F2704', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-23CE24', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-9029BC', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-487C09', 1, 'SOLD',     3, 'Ghaziabad', '2026-10-07 11:05:00', '2026-07-02 09:00:00'),
('MT-B1023-3D61BB', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-B18145', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-CB5301', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-A16811', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-CF20EE', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00'),
('MT-B1023-F14E87', 1, 'IN_CHAIN', 3, NULL, NULL, '2026-07-02 09:00:00');

-- B1024 Amoxicillin: with ABC Distributors.
INSERT INTO packs (pack_code, batch_id, status, current_holder_id, created_at) VALUES
('MT-B1024-CEC213', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00'),
('MT-B1024-026DE1', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00'),
('MT-B1024-21330F', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00'),
('MT-B1024-6B0159', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00'),
('MT-B1024-3A4FCD', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00'),
('MT-B1024-F8A892', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00'),
('MT-B1024-044952', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00'),
('MT-B1024-076A3A', 2, 'IN_CHAIN', 2, '2026-08-11 10:20:00');

-- B1025 Cetirizine: a consignment split along the way (pack-level journeys):
--   4 of 6 packs went to ABC Distributors; ABC has shipped 2 of them on to Sharma Medicals
--   (not yet confirmed, so IN_TRANSIT and listed under "Incoming" on the pharmacy dashboard);
--   2 packs are still at the factory in Baddi.
INSERT INTO packs (pack_code, batch_id, status, current_holder_id, created_at) VALUES
('MT-B1025-075FBB', 3, 'IN_TRANSIT', 3, '2026-09-21 15:45:00'),
('MT-B1025-A61919', 3, 'IN_TRANSIT', 3, '2026-09-21 15:45:00'),
('MT-B1025-1AF9F9', 3, 'IN_CHAIN',   2, '2026-09-21 15:45:00'),
('MT-B1025-A17FFA', 3, 'IN_CHAIN',   2, '2026-09-21 15:45:00'),
('MT-B1025-C4D7EE', 3, 'IN_CHAIN',   1, '2026-09-21 15:45:00'),
('MT-B1025-6BA755', 3, 'IN_CHAIN',   1, '2026-09-21 15:45:00');

-- B0991 Pantoprazole: reached the pharmacy, later recalled (see recalls).
INSERT INTO packs (pack_code, batch_id, status, current_holder_id, created_at) VALUES
('MT-B0991-A96F09', 4, 'IN_CHAIN', 3, '2026-03-06 12:00:00'),
('MT-B0991-450DFB', 4, 'IN_CHAIN', 3, '2026-03-06 12:00:00'),
('MT-B0991-02733B', 4, 'IN_CHAIN', 3, '2026-03-06 12:00:00'),
('MT-B0991-73A258', 4, 'IN_CHAIN', 3, '2026-03-06 12:00:00'),
('MT-B0991-E08936', 4, 'IN_CHAIN', 3, '2026-03-06 12:00:00'),
('MT-B0991-2B2337', 4, 'IN_CHAIN', 3, '2026-03-06 12:00:00');

-- ---------------------------------------------------------------- transactions (block_index filled in by the Miner)
-- Every handover is a real custody transfer: the sender shipped it, the receiver confirmed it
-- (received_at), and transaction_packs below lists exactly which packs travelled.
INSERT INTO transactions (tx_id, batch_id, tx_type, from_user_id, to_user_id, quantity, tx_time, remarks, received_at) VALUES
(1,  4, 'REGISTER', 1, NULL, 6,  '2026-03-06 12:00:00', 'Batch registered at Baddi plant', NULL),
(2,  4, 'HANDOVER', 1, 2,    6,  '2026-03-20 16:30:00', 'Dispatched via road, invoice XYZ/INV/0412', '2026-03-22 10:15:00'),
(3,  4, 'HANDOVER', 2, 3,    6,  '2026-04-02 11:10:00', 'Delivered to Sharma Medicals', '2026-04-02 17:45:00'),
(4,  1, 'REGISTER', 1, NULL, 12, '2026-07-02 09:00:00', 'Batch registered at Baddi plant', NULL),
(5,  1, 'HANDOVER', 1, 2,    12, '2026-07-18 14:25:00', 'Dispatched via road, invoice XYZ/INV/0877', '2026-07-20 09:30:00'),
(6,  1, 'HANDOVER', 2, 3,    12, '2026-08-05 10:40:00', 'Delivered to Sharma Medicals', '2026-08-05 16:20:00'),
(7,  2, 'REGISTER', 1, NULL, 8,  '2026-08-11 10:20:00', 'Batch registered at Baddi plant', NULL),
(8,  2, 'HANDOVER', 1, 2,    8,  '2026-08-29 17:05:00', 'Cold-room storage at Delhi warehouse', '2026-08-31 11:00:00'),
(9,  3, 'REGISTER', 1, NULL, 6,  '2026-09-21 15:45:00', 'Batch registered at Baddi plant', NULL),
(10, 3, 'HANDOVER', 1, 2,    4,  '2026-10-15 13:00:00', 'Part consignment, invoice XYZ/INV/1093', '2026-10-17 10:05:00'),
(11, 3, 'HANDOVER', 2, 3,    2,  '2026-12-01 11:30:00', 'Allergy-season top-up for Sharma Medicals', NULL);

-- Which packs travelled in each handover (whole batches, except the split B1025 consignment).
INSERT INTO transaction_packs (tx_id, pack_id) SELECT 2, pack_id FROM packs WHERE batch_id = 4;
INSERT INTO transaction_packs (tx_id, pack_id) SELECT 3, pack_id FROM packs WHERE batch_id = 4;
INSERT INTO transaction_packs (tx_id, pack_id) SELECT 5, pack_id FROM packs WHERE batch_id = 1;
INSERT INTO transaction_packs (tx_id, pack_id) SELECT 6, pack_id FROM packs WHERE batch_id = 1;
INSERT INTO transaction_packs (tx_id, pack_id) SELECT 8, pack_id FROM packs WHERE batch_id = 2;
INSERT INTO transaction_packs (tx_id, pack_id) SELECT 10, pack_id FROM packs
    WHERE pack_code IN ('MT-B1025-075FBB', 'MT-B1025-A61919', 'MT-B1025-1AF9F9', 'MT-B1025-A17FFA');
INSERT INTO transaction_packs (tx_id, pack_id) SELECT 11, pack_id FROM packs
    WHERE pack_code IN ('MT-B1025-075FBB', 'MT-B1025-A61919');

-- ---------------------------------------------------------------- scans
INSERT INTO scans (pack_code, pack_id, result, city, ip_address, user_agent, scanned_at) VALUES
('MT-B1023-2D81E4', 2, 'GENUINE',       'Ghaziabad', '103.21.58.14',  'Mozilla/5.0 (Linux; Android 14)', '2026-10-02 18:52:00'),
('MT-B1023-487C09', 6, 'GENUINE',       'Ghaziabad', '103.21.58.90',  'Mozilla/5.0 (Linux; Android 13)', '2026-10-07 11:20:00'),
('MT-B1023-2D81E4', 2, 'POSSIBLE_FAKE', 'Lucknow',   '49.36.112.7',   'Mozilla/5.0 (iPhone; iOS 18)',    '2026-10-09 20:14:00'),
('MT-B1023-7F3A9C', 1, 'GENUINE',       'Ghaziabad', '103.21.58.33',  'Mozilla/5.0 (Linux; Android 14)', '2026-10-12 17:03:00'),
('MT-B7777-ABCDEF', NULL, 'NOT_FOUND',  'Lucknow',   '49.36.112.7',   'Mozilla/5.0 (iPhone; iOS 18)',    '2026-10-10 09:31:00'),
('MT-B1024-9C1E00', NULL, 'NOT_FOUND',  'Meerut',    '106.51.77.140', 'Mozilla/5.0 (Linux; Android 15)', '2026-11-24 13:42:00');

-- ---------------------------------------------------------------- reports
INSERT INTO reports (pack_code, scan_id, reporter_name, reporter_phone, city, description, status, created_at) VALUES
('MT-B1023-2D81E4', 3, 'Priya Verma', '98XXXXXX21', 'Lucknow',
 'Bought this strip from a roadside vendor near Charbagh. App says the code was already sold in Ghaziabad. Print quality of the foil is poor.',
 'INVESTIGATING', '2026-10-09 20:20:00'),
('MT-B1024-9C1E00', 6, NULL, NULL, 'Meerut',
 'Ordered Amoxicillin from an online seller. The code printed on the box is not recognised and the capsules are a different colour.',
 'OPEN', '2026-11-24 13:47:00');

-- ---------------------------------------------------------------- recalls
INSERT INTO recalls (batch_id, issued_by, reason, severity, recall_date, active) VALUES
(4, 1, 'Declared Not of Standard Quality (NSQ) in the CDSCO monthly drug alert - dissolution test failure.',
 'CLASS_II', '2026-09-28', TRUE);

-- ==== digital signatures (generated by com.meditrace.tools.SeedSigner - do not edit by hand)
-- Each demo account gets an RSA-2048 key pair; the private key is AES-GCM encrypted with
-- its password (demo1234). Every seeded record carries the RSA signature of the participant
-- who performed it, so the verify page shows "Signed by ..." for the demo codes too.
UPDATE users SET public_key = 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAky844hk0hCKK8yr6UzCCPCH7KRmBFh6R30VNwpSC3qE6nJOdOQYrXpxx0Ef51lN/aI25r5i9jzS7ZgwnZ6lIj62ZzVAP7hC/kmfgXJu0oLfwLAeu5SucR1EZpb8I/IfaxkpjnV9GFOZVF2UDt2wPAlVZvkx2LEYTskpb213MT1e/fYAy02KvtmoJFCldFPBtHYtJb2hLTIhUaG/wxW4pVbi3dIZhxD4Dp7pNcFcDiLk44xhXf/0UAxeVQWtMr2nymtPJGIRYlyJqzSaqaEkvKhYB5vsEj104h4gEKJNW+rZtsgalVLtet1nvmkNtvwh834La+Dl9ojrr3D1jlJIpYwIDAQAB',
    private_key_enc = 'v1:dD0kBrOQNGvYs2CIdMBcqQ==:1SGc7uqMJFpB+cC7:UDGJNpV14IfDft1U9rvDfqLvZHZ5uf8vDC8gwdU9wc+3YiY69JYCJRV9P4bAR0DstyDfK4ntnUg3wo6w7zRHHY4hnjsMM0vvxqcXRibvZa/x8DuZEAOYP3Auuh5A6EACb5QBS+vkLHWkx1IL+AaX/dW0Z6d4NFwB0Qeg3kNV3CFCLPzGdHJrdOHwo36DylGigU5kxlbOJGu947VW3b7vpYtHXqDRZ/OornL4XNXb+692Y04sm/ckH1BuDGc4FaE49m6w+NOmcUADcPhtCtdeEh/YD+3ueoNWrqXj/E0qq77OCajHHXDwR3zkl2v2tZ7t+zAapFG2+P4ExLy1WPJUy5Q9SowHIu+/ibqD1iU/pU2XfefF+ZLe3HYE2OFR5JTIekHx/dvjE9AjlZVBh41kCW5JFFKbEppgItkGTPEn46jIs+vWJrCnJcPn79rbFU8UNVRIc3EExh4NPggpc5nARgnt9I86fLZ1tCawlq6+KwTLmshspG1aywwFP1mJZgIkcr8gzQtZU/IcGQnxh7c5iSd35UgCzutjLmJr/0AFpBAjrmSmDJYuhNqwuzPHx5WtmvFihdqrqVgK79psVtdD0FjVUg2u4/mrEva6TwJPYTPjM2X9i/BKY/QwKgNNEkUio08yWmd4RyLFiVEaZcOzlgZMXwlXY0RdQzKN02D4pJR7bHMWvfvn5R66sp95SeGrpLZ2cEuvVT92cAjJB43Jd/zrEJ5FMwtUraq8Cg0ewCHHbxOoEaCuOhhqyNj6gYFil7LQUxpLZz3aa8+tbHpR51a7Bb4RqU++UASw2lkwSEgWzWH57EOxEd1gBh6QPZSJgnjZNCKWfm4S4fVn7EwYhxeE6S2zGb8gyGd1go7+Pi4pa+qLpQ5T9cnYKNRmbQmzwSDnh2MwvuC8V1EZcSe5okFLybPnDMub79cRLVUouwsq2yoc9WDcP4S0kWmZZ8gYzcpX173qv8frfl6lkyF0fBCfrxKwtw3kXjlnzwGgbdS7mrNLkaY/xwSEa44lKO0XnhBhcKH6Ddh3yBS0pxFaD31a89bUR65BqptJmuZacxu3rPp79RdUWd/UYMyntFVJRxdrSpCi1IOyy7bD5WKlGhpfo8x1ga6Yk86D/urwnIb/CyQ9r4vJHjV2Wm03STwemLSm4sj/ogsNFVcaQAW2vV31xTY9mhK6M8+OhB7iyzkhHelTXYHolTxGhlxZxODQWNcz+Gj5G7ilXnqGhvMpmIMEfc625y8RST+oIhehWr2prcKWsGS3QpiNe9qMiQLMdNYATReHhcT59u1lpxO977bugCYcf/IfcXaLC5BF3xsRWe9bb80Ls9uTKLKmbsZhtXWYgAsk0kyxth0WsfbSU3m9d41KRHgvrD9VPqGJP5rGypAlUVwmWZ/1mM5KJnTh5J3MfJDkNoYDtG3wDGDRNibZLDTpA3tsqkcGzMAaHMGwS5jJQDZ7s6QoJ7tpvxka7c2GNkcV7y6sizBuf78u5bO5k9R6h91jRmZK8JCUO9WD1i3ZSNoxnJi0cT9j59fYrVM41ldCg81WK01ZvDSBKoZ09PVLn/TwtMW16PnROiUhPCONTuLe5Ku6DuTPp3so+7UH4HXQAw2I0U4OPlDP7oPsXZXxJYvMJbQpNbh2KwNSBg=='
    WHERE user_id = 1;
UPDATE users SET public_key = 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAvGZPQzBejHqEP05Xa6HbIPztBGDqS4CqBAgSMhMH20uBpDtFPh3oXC7Hnolh9wl96+c+H9cTmNFrDN4kuIb9g6xsGoOeK/q4jP363p8T54hXa9Y5iY758Oh0wCpopi1OsEjLWnZIdxsFSjfPoRH47cNV/wVVYr1vctmvl1JP0vhGeW2sM+kwkCDCffRhcIyUZyLQaTFs9w421xETSB4iSz5IYfaHZOZxdtMuRo+DE2jf6FSO386++jIarcmDvJvfggKo/T1uX9xKZav94b6l1D+x6cT8FWQCkrAoXgPgqYtDMlKTfqCEAZYS2hibNdtikd3LGCP+sleN20lfGWuCaQIDAQAB',
    private_key_enc = 'v1:1CoztmJVAaJwsmP3lrh+AQ==:7HY/IO6X+OChcqxj:XQXYZN9lg6yBgrUOtEq30Dj8L9UZ3qdXwDP1WGPvgGFfDzVY7e0y2TF1pDoTsmmVdZs0b3jTjQ2aANjF3rmYA0lrd7/8S0hXl1OBcKkHTtOIgiu0EZCausZCRMLgqPOvV1f4Ay1pYuH3RSOfnV4Ip1JuIh9ASNSFUM2uoy2ZHuShha4FdQvrFxMNlO/4GM52sBvZL0IRI83PsxYbbwrHcKPWuFCSTDRMpPf4rEl6SVGJI9+UmQbnQTUJlbE4dCFhWiV8a79r7QqcHMB+GUhXwqqVNr5G22iIgIxaqTVhAJ7cjN3BgPdKpkkGmr9j0QcO1N9FBI6d/hLh+NePvyehapCg5y0/K4so505A+IZ/ucQqTzvHQ9lOX3Q6USsE/8EjxrqzrHe6kFNr8XZ/jCAx0kOHWVVmsK3Hj3yOzDfSQizpZOJutOj+oChEozRFcHMXMx/juYZhpSECCxfZcZ8NPXf1qidkdlWfmytpfpSSHWDX0LxgTklMeq0bY96hFbnjVG3CkJp5UCRN9HqUdoDgSmsasH32wuw5Zv0ovE9MiMhgQokH5RfPRSG5v9Hj0nvDCUHKKOZZFMv07eZzh+BydFzbigd4G2NOX6ASdGkego0VtdsSN9l39V8X9LIRhDNy2k6J1gZmgipDSKEtg8BjmV/vheebRK2lWKCo5n9DkM2UbXlunVvm9zSVdxoir9ArrYBiCDSwqAWHJBQunS5v45AKA1EavZc9O6FIYRfgkMGasqixODultVW6zHVd1pV102ZUsz3uUcRs7BK5g+f2ZDi06v82Rz3U1C9y4QIXpumSMr/rshMIW+3+pb/nLjZYztq6u7jFAgBO4l8zoQlIL65veOA+V0N22ScqN5sV4GyaFbhnnKAsuzHzEvmZzpfRRy8eRZ1rbFYojQRGgHgpxlqK9EVs3CEBGVqY7CEbmm4mgTmVf2psTzpPDcFiMOYSg9msvTBoZ/bNzmSIW750soPrSYZ8zrRSY2o8kEevQjo26JSAI7p4w2drsPG3dAwokeKowWxZcHbtqDCgK9uNycgnVtVT8kqOihxUvqW59FdINqQRlQUwvXu63+FIMPbdTRc49rU0OZjU5TzbL5+DA1n+w8xFk7MzeWQ7x8Mth1akKGwmSnYYONn9kayoCWOk0PySPTQ42accI5TlGjM+PRqJpxbOAgvYzdaBc4QNjjPoYbqg3d3aUit5xUQr3kLDbLmx9yeXYPDubhpoAbwYP+OJqfOMti2MOw5fNQl7QGUH5KDYXq7Bkfh06UczWgVCAYxysppMQi4p3kpw+asikP/1zaDbO6OXH1sjXXvhWHClTNvPP5sda3oXWl3ADPLcQzO+F52aUN8NW5HrICicIdchnm/QIUXHO/YUHFKIzkws3hhswm+DvMW1iRYTx3fQgL8YzfsbiKcDTo13+r+c/+w2Os+3MM6bILbKI2YWXvlskUTYV58i06Un0Q0zl/eq+AfuJiqajPHfgHENTjsiGnvt1Fq/ARY3hrvYPe2x8TOfF9Z1EUIzN2ZOsvcDtUwn1RplIoohVMDSutlwqpaJq/amGnM/iFNZE/+7k+bAgHwLHooZpFyIMAHJDu1lIQDXPVNIH1w+PwS0QfCHOJeAjfFMBR/9D8MWyMXBECuQthKr'
    WHERE user_id = 2;
UPDATE users SET public_key = 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAmPAGlV7o+Q//h6FLPSgvdKZOXc9fltMd0+0r82t0BF0BNW8FsLtbS0vvPyfTqCg6ql5e+g2tgJp2UKoobHfKf9O5BU2qZtkE9ADSXNruc5fgXoR4Mgf+k6E9FWql3UPl0/cPDcWHNHdFTSR8jNbQUEhgd+YVJXmoOpJggwXcEgPkQraylMWYEnFglViRTDloFaTqSyzE2YmKsg5qruI7fPDckm2IbygKXjf9cqaBHYuG+X34ie3INN8EHkOKTAee5mLF5zGkGFzQ7oG0d0t7vRehgLzLT+NTz7K+5SzMCvSjEtCvhb4CNpeO5NFwIdoKpG2ltkaZEcU0Ql9dV1coCQIDAQAB',
    private_key_enc = 'v1:GNd8k5wriI0/5atRLSTImw==:6XHm1/qQyasvbJbr:2gT6T15dKQ0UajPVV5jLE3yWSAdornsrknZ9FLWi7j5EavF/CQyxgtVwNUNhDSmJ0WsC1nrRbqiLwXcIYkYGzjaMZQhomxoRFsf15jy3Wb9VnDqU9hgHIZBmWlMrIUbecSKNzYD9w5GoRPQCM9hUi1XAGrW/ct3qY1jDAYbr3Nm+tcgtRRxA1hk0h5XdW9+yyiYUGzR0SakcA7VR8M/IhNSvpVPup+4iZMIUitIjQfdQaYIb4qp6+AeokbFf1nve9rZoIgOWtqNN2ob62PRH8eoIak9kzXYMqscC4Xf+1XCX5BlmBCpSrxhtuHOw+E2O1KQ5FFh1HBQ83snP2MfJQDr0xWyq5qNMcKIaLeQ/vzU7/pK8YT5yZvvHU7KQVOFt6npiRM1+EObJS87YJir1u1HODQhR0FrjzT42NmRsgDqO4xpf8LX33rrNpcol+glUMEfT0TW6xxOYIK3z4dpSv6RJDB6Ckq8829GS17Him5z4Bosr319tmHf7HGnGaFnJ/tgMwKwaEnZr2AZ6eamvSt3OzwdALywM/RGLLwEPmBkVYFJgpUz89UY7gYqIYQ2QJVuMo5iHSv3Vyt0teSmjzOadlLUbJbVFaS6QjJaaafdUiaIpUp4zpjVaSpnkOlGRL1BxdFK8ArcaU6la3gTeY5Ux5NLmmd8l1YPRsmW7tl0fjclO3C/FxyYOjjvF9f2jMgvVFi1X9JUdoibSEXTCjdIASS+5NpXofY3RNz73i0XzZrOPpNAtGTYeQ7K0j3h8WtbcMwaZHuH3E4jZwh2gloH+EwdAqum6M6eTEbX2RoNINysGo/gooRFD3d2RKBvg7+yCYFpaTxvv3tA1oVv7+r6dfBwKllNE3Hq5whecgxuWFWvFnDnyQf8S4EPfBTvP7YrBzGo8+DIFLXTEaUkFLNA9bEf2XUOJRG3xCtPZsy6U1fAAqarjgsEF+L1PMcvFeLmTb1DLDM148exxmVHECBMb1McKFRa8ozDCwXcRZNqc2jEQHgVPbCTnT/JDLSmvpv36Kawv0KzNWJ8pceWxjtyD4ysDl08K2zSkG33AJPIcacxiqTmXZ4AnYfLJr1AoBTK2g/Mw3cPMkuQM/cW4TLKDrqzN7YCMHSdGuWAuNNPTlx2xxt56HXJxb91WPJ8zDi20NIVTrtWIfWDYnga8ts7XrLTl1BzrVxRBTTtWzXTz7D2FF1RfPI5BeKSSQUUdwAACznpu8ncSV0VhJuVPcD2Rx8OybPEasOKvHO6KJ+lL8OnM++mFf0mbVPhMokCxcGLtbPTucSekJ0t05/2pEIj1YEyrfac+ok8XKRnboZNRPHg8hVWka3PP/VJsnwB2K+C0AO5BI4pKFW8rHVhRJqlIPHbdUctgeYhhaIfASvKA68v75yoDz/feQtw+OlAQxMbZKD5VIsugowXJ8lFRts5EeJt2uS9OEoiUCuvP4ZUF1Ys8V5EViIDXh/CyESjN0wYgiHrubFRQBQutnjkRHzFn1Xi5AR10tlTY0+G0Na3eGubwZG8UGQkiKSk2XYtUCanJGkKeicSJiMNKLgtAMe+PjuJX9wYXYjBpsV+HvGxcZViZ0ubvAkfQrafKycwF7kHN2wMf+pimhhnKU9e2FP8Pa2a0AlwT9k+FIlnFMtYZ'
    WHERE user_id = 3;
UPDATE transactions SET signature = 'etJ6CQA/aLL/mhdq4LWs/lTnt5yAKwZg2tiiWW17zO7NsvNdS1nKqoAnyxY3a9gA7fQtsE5sE8aRr59w807sBG28/TXg71kyV+ftVRpN50LKErg0JCrGIfDbDadw4/Rj8gurw1dlJVxDibz+hWy0uj9uZpi87KcLeQrF4SZ98Pr+AkP5nX3GDhn9dckfBLuQuLxlZaM0G1q6CBAjcusn9mGjPGc6Lp+jpO1qva8tIPcb6Uvb6S3ItPO+G4n9GGOc5aKa0hP2Z3jIERIO0uvaMkR0qyPuQANQ1x/7Ujz5Q+DnoL8dUQL3UW9mVaQ9Rv3qLr/iAjVlUhmP3fyxsqXoWA==' WHERE tx_id = 1;
UPDATE transactions SET signature = 'N0jYUUuC58nuPCK2/9Zwel5BLzKBRARLMI7HJlmo5NWst32RA9DXSSDBvQ19d/Y2j4cpIdKKC8ggYtaC+l6Kst0dxFtoS/qxFT/9kTxDBxbXz2cJPdw05nawXSGERHajY1MWYsWgVPxKEHaRpAeKhi3BneHq7yh2rVPQoQJ4IKrWjO/ljWM9NeEVFeuAJmfDounhUO1aQDwAgS+C013lSZDsPks4kmQS0entbb6HxoGEl0hLdzFrkLXTObgIVfdFUAhKIUkNgewngPHArdZyvtngCuUZefMhepwDqAFpGmbVnxQHgPiNLmiksqhLsePhqBlBiegIdrFQqOid9EmHkA==' WHERE tx_id = 2;
UPDATE transactions SET signature = 'k8dFhzniUJRurhD/W+EXDoR936F7LeR3bNN4KwcYrNlS/MLqlTdC6iXq8HeQ26+l9pUlpz6iQzJvla2K8fHz53DM8ir10eQRkTJ40dsMraA9YpI6cSrXBxrK8HD2lcRB8qpgK1YLxhRypYAjlgqxy4rDCTYlGAnubiGmUGRh9Xwr+YV2UAaLbzmzpWvKW4tJomkq/70hYvORv9fg+rPTOwFl0QE7jZO5oHMUSYTcR+4xn1C2fcBJnVsNDv02C5cVU0jRLN+hUPOO2OqljB5YvRFNyE6LNRzPX0AST/MwPdTc6LWwTuRl260uM6g4KLNA0VWp1G5r4K64H9FcYHVVWQ==' WHERE tx_id = 3;
UPDATE transactions SET signature = 'Tg4KKGS2OLurtIW1AKSZ2gDKiy+r7ZAXoMln83HVOmdVCRoodn9zFxvF7qUJTete83MZN3+3lncqho4iKQ5c5ItLHIHWLvG2NYlkXe8pjruiaHbr8IMra+ph9xlK+2LwmT8L3HozCdC86Q+vp00trqIzqrR8ynSSNk4WZDCToy9sEoKDFILwO2BfLbqM//yA5JHs7k8UIW12E4h9QbFn4TLyj13ZJ2Qo0JZYvkPDY9kSlNkYjxUayluEVyVtb0wYfcR7YSeggYrY7TZZcyigdrKLaEKEy5fUg9ODkB9/xttBmiliDXZa0IR9e/u7EBcOD1a/4agaV18pnldekaL6xA==' WHERE tx_id = 4;
UPDATE transactions SET signature = 'FGGsDftuL3T+uSVcD0hEoXpB7rY+048JeGJjuEdn8w9VOmypOX4qpDFFuZHUVe9/54XGofQmm3e9071R1nLdwsiJdYOEt5mI0Ejp16q0gQJmasvf1Q48PKp73Y+O5XsDnjtSEcsm5jgcbMwB298r6Z8nFYF7NfFNjDJE7Ude+p01IgPPuIioMC/h8AOhUFO5CNgeZI0erlJYWiY+FMKPsn1h1aq/hJJGkqfMepU6ZsAbJq1ihm8ePxnIHoG86Ul0UtNGgrzckKHF2oAyLd+0lFg1o+KncQn2CR3juSAV4B4M52zXtxLyxhZqb7L8cM0coVxxeqkZyn/luyR4jnuXpQ==' WHERE tx_id = 5;
UPDATE transactions SET signature = 'FZKAsPqr0lKYu70L/QoCecVltGi2reEbdArsba02mXryib+iol3TpmY0djSk5CxAi2MHytN/as4bvl34EMp7MR9WDty9yi2HWvAHehlDMkYYWBvy824GrbKw0V/V6GkDA675hdR77ez4vmBFrZ1pSIvpCBDulVxyAIEiRyND+vVfV2S4AcS5WUDWE9bL2Ea7vDTB20JvLYNXavtdEOFdjCU9a6IfTaASJBCjVieRFAX7ntWMRKa6ixZnzrkGrWWInBuFZ5gxysst3nvRpjgv4V4qwNmB/VukOivn+Gx2xBbgmyjC5WE3FL7XRL1QwAr5cZ/Q+HSpduF/IFqZrRj+yg==' WHERE tx_id = 6;
UPDATE transactions SET signature = 'BW/9RB6yTIrJ249P8byUsFeN8tEjhjyzEcRTpWh58Vjp5f9h8yC9q3RiB4gt+CGgl8ld6umo8W3emaFuZE4Q+p9A0GAXYn50OGOKfjith6Mn4Q86izt8C/cia+sY97Z7lzWUQKh8PfeZCf5fVxNLmgsCQxz/BkZKzAUQWbU0NntQG5jnkSxgp3FNv0A1p27eKMA/3MB+n7o2n5KRuh6BmjgdzJaZ1HdFSGu4OQs/0g80KO3OJU+Ii+Fun7Tr/AfInteOFX2mFu/b1Keaa+8iNgY+qFtzCj9s1BgAcdV/nyyaORYhYF+gfmMogZumi6C1pq34Mw8ooal5YrwbrzqPQQ==' WHERE tx_id = 7;
UPDATE transactions SET signature = 'h9JJ4O5DDSFs2qAN8ucNyn4VO8Ypu3llJifadh2XHN4QbPexFP3ej2WRQaJPm5XTzxqxX83h+mwqY9fUZxqQU5Ij0NtDT5PCyyQAZUXHdgbep2xWHYkuYNXa8dyoGY4aGNHN2aySZh03w1EW67yjAb/IDA5ODTcj5Jf15lAwgRaV8Wx7m5Y9BORXlTAABw8jYqRdVI1yeEDFkuG2+viFpuN6LMfinzacjouxYrXR0ZnL5IcqWqSJXPuh8N5fHA+XvNDyLbbgRCCVo4TRnC+JCl6cDqFPp/SJKS0zu302ctNRBIFDonwRnOW+5rqZnTfD0Zs8Z0i72DVOjhtFWwboBg==' WHERE tx_id = 8;
UPDATE transactions SET signature = 'dZb90IthBcCm8kYmqn7b8/S/QFkBmXr1B7THAWeimKb9w5/cDapU0xqbbFl5Czvp8og+qXDRMOK4faxObPmkm2afL4odrq1zl6fTpm7gjPpi1aYUu7ioC9rokjL6Vbs1gpoJvc1kRzUwERRH+qKctMdf13POC2Iw5hxrlJBjs5/BAADsZLszTGIx4Id+UELAVPrRF8tsE9rCeGRsijrx6coJTAyBwxgd61+mOTwFZKUfpDb2Qi7raCdtcvj/V7d/0oep+lKHDqHHKG0K+XF5yF1BlrXSWeXtJZfLIp+gT/xWDHQAzrLm00FGxLeHl48QeQdUuAu7Hjw03HlNnmJmrQ==' WHERE tx_id = 9;
UPDATE transactions SET signature = 'BW26hLpGPwpBw9byIFkZfLUjVwSbBqqB0aq74ytBSQ7hrhG00HrUQ2ixsH7OYYR6o8FNgRJvWXrH5MtWn/W11JzTBQFvPspw/h9XKl3DSZVmk3Mr8wvN36ZE2Rxdq9ihXGUlnwPbyKnrJTRkIy4Ry+dHNIczDC4qfNfOXLI/H/gp5REePI4eWEGC47CgREvhTMI2c6cNloawDUZJBK7b7qlp8JJ1J5PWRcR9QSjbKobK4MtAQBnISxdGbEguShrTAau1Ns0BySq37BPjE0CNebLZpuxXGz+f5ZLVtX8pp4zKBeFuvJOgWnifLUuASfSebn105NX2GLtRrPWWBsOlzw==' WHERE tx_id = 10;
UPDATE transactions SET signature = 'bNhfOnQX9aXHqTwm3K8ETj8sFx65eJrU4CQu7eVK1XjqK511srb+XRsdEJNUSihE9pt4w4hs7G35ooi4XT4lR9Axv3Q1TUVTw2c7T3L7E5LH8MWrhrcQnlGTKu4EXpv9C3JUI8dty12lUUvXPh1RmtJAe09TadTjmRDd7use0nat071Eu/SrW03aeBWQnl30uN21qik6ExfmC1Qfy89Fg3D5iByR7D71ry9isQa1ZD4q5lwz/nNWrAJh054T+7gt7MeD8oEmDsfNR1FrMz3v/9XlE+QMi6PIP3XWdnTcmfVDHxUHa216TEtKlH6+NHE4PvGGJ2XwIhB9d+xNWbA1SQ==' WHERE tx_id = 11;
