# Madde 2–4 — nesne, müşteri ve görsel sipariş QA

- Stage 1: physical stock trays, level-dependent food and cut slices unchanged.
- Stage 2: no serve button; actual plate-to-order drag; trash container accepts plate tap/drop; wall bell and telephone prompt with current cost and yes/cancel icons. Five-second expiration and model validation prevent accidental charges. The menu uses a home icon. The help action uses the same fee prompt.
- Stage 3: preserve model arrival/readiness, independent patience, four-customer maximum and existing meal/payment/exit states. Perspective walk from visible street toward each reserved service lane, rather than cross-lane movement over other guests. First-day cap is two.
- Stage 4: day 1 first arrival only when a baked waffle exists on iron or plate. New order bubbles use pictures and graphical completion indicators, no prices/text; thin patience indicator adjacent to bubble. Preparing without orders is supported.
- The existing 120-second day, economy, stock, security, recipes and audio remain in place. No stage 5 changes.
- Regression suite: tests/test_object_customer_orders.gd; adapted legacy tests for intentionally changed behavior. Visual fixture: tools/capture_object_customer_orders.gd, invoked by current visual QA on the object/customer commit marker. Desktop/CI render, not a physical mobile-device test.
