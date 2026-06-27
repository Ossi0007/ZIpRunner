-- ─────────────────────────────────────────────────────────
-- ZipRun · Seed Data
-- ─────────────────────────────────────────────────────────

-- 5 agents: mix of AVAILABLE and BUSY, with Sprint 2 placeholder fields (zone, max_capacity)
INSERT INTO agents (id, name, active_order_count, status, zone, max_capacity) VALUES
('AGT-001', 'Priya Sharma', 2, 'BUSY', 'Koramangala-Indiranagar', 5),
('AGT-002', 'Rahul Verma', 0, 'AVAILABLE', 'HSR-BTM', 5),
('AGT-003', 'Ananya Iyer', 1, 'BUSY', 'Whitefield-Marathahalli', 4),
('AGT-004', 'Kiran Nair', 0, 'AVAILABLE', 'CBD-MG Road', 6),
('AGT-005', 'Deepak Mehta', 3, 'BUSY', 'South-Jayanagar', 5);

-- 8 orders: all ASSIGNED, spread across agents, with Sprint 2 placeholder fields (zone, weight_class, sla_deadline, capacity_required)
INSERT INTO orders (id, description, assigned_agent_id, status, created_at, zone, weight_class, sla_deadline, capacity_required) VALUES
('ORD-001', 'Electronics — Koramangala to Indiranagar', 'AGT-001', 'ASSIGNED', NOW(), 'Koramangala-Indiranagar', 'MEDIUM', DATEADD(HOUR, 2, NOW()), 1),
('ORD-002', 'Groceries — HSR Layout to BTM', 'AGT-001', 'ASSIGNED', NOW(), 'HSR-BTM', 'HEAVY', DATEADD(HOUR, 1, NOW()), 2),
('ORD-003', 'Pharma — Whitefield to Marathahalli', 'AGT-003', 'ASSIGNED', NOW(), 'Whitefield-Marathahalli', 'LIGHT', DATEADD(MINUTE, 45, NOW()), 1),
('ORD-004', 'Documents — MG Road to Jayanagar', 'AGT-005', 'ASSIGNED', NOW(), 'CBD-MG Road', 'LIGHT', DATEADD(HOUR, 3, NOW()), 1),
('ORD-005', 'Food — Bellandur to Electronic City', 'AGT-005', 'ASSIGNED', NOW(), 'Outer Ring Road', 'MEDIUM', DATEADD(MINUTE, 30, NOW()), 1),
('ORD-006', 'Apparel — Malleshwaram to Rajajinagar', 'AGT-005', 'ASSIGNED', NOW(), 'North-West', 'LIGHT', DATEADD(HOUR, 4, NOW()), 1),
('ORD-007', 'Books — Banashankari to JP Nagar', 'AGT-003', 'ASSIGNED', NOW(), 'South-JP Nagar', 'MEDIUM', DATEADD(HOUR, 2, NOW()), 1),
('ORD-008', 'Hardware — Peenya to Yeshwanthpur', 'AGT-001', 'ASSIGNED', NOW(), 'North-West', 'HEAVY', DATEADD(HOUR, 5, NOW()), 2);
