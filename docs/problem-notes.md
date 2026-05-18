# Problem Notes

## Transportation

The first baseline is a greedy least-cost allocator. It is easy to understand and often mirrors how people sketch an answer by hand.

## Transshipment

The first baseline enumerates feasible source-hub-destination routes, sorts by route cost, and pushes as much flow as possible along the cheapest remaining route.

## Why this matters

- these are foundational OR portfolio problems
- they show network flow thinking instead of only sequencing or packing
- they make a good bridge toward richer supply chain and routing models later
