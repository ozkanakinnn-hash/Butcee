# Waffle Ustası — Aşama 3: Müşteri karakterleri ve mizah

Scope: original approved shop and kitchen, all 28 stable catalog profile IDs,
existing recipe gates, day length (120 s), payment delay (1.72 s), discount and
tip formula, security incidents, progression and offline operation remain intact.

- The six original frame-by-frame character rigs keep walking, order,
  disappointment, eating and happy poses. The other 22 profiles now have
  individualized original portraits from the existing in-house sheet, separately
  transformed for their personality, facial mouth-patch deformation during
  reaction/eating, and a real item at their mouth/hand.
- Four motion groups (gentle, observant, energetic, impatient), five bite
  cadences; packed products are carried, cups remain intact. These are
  view-only, including low-quality mode, never modifying time or money.
- Six short situational TR/EN captions per profile (168 pairs): greeting,
  waiting, wrong food, happy, leaving, returning. First-day tutorial remains
  image-only. Existing six voice banks and independent audio settings remain;
  the new lines are captions, not new individually recorded voice clips.
- Customers remember successful complete orders. A correct complete basket
  grows affinity; mistakes and missed customers do not. A favorite may be
  ordered only if currently eligible. No bonus money, paid feature, or new
  currency. The bounded schema-3 optional history is backward-compatible;
  malformed optional data is dropped instead of erasing valid progress.
- Dessert critic (existing vip ID) and food creator (special_guest ID) have
  distinct visuals, comments, planned debut/occasional special visits;
  existing unlock days, prices and tip formula are kept.
- School exit/tour group types use the existing daily demand budget, no added
  arrivals or persistent queue; at most one short paired group per day,
  with independent tickets, separate delivery/payment, and actual free slots.
- Android test package isolated from older installations.

QA: test_customer_stage3.gd checks all 28 profiles, distinct art and bilingual
lines, motion, reactions, normal payment, return/history, eligible favorites,
group budget, featured visits, malformed/older saves, and render immutability.
capture_customer_stage3.gd renders 7 roster panels plus group and service scenes
from the actual Godot viewport (deterministic QA fixtures, not device footage).
