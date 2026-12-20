# Independent Issues Monitor

Monitor 1.1.0 keeps the registered `ae2issuesmonitor:monitor` block, item,
block entity and menu, and uses Core's single incident history. It requires
AE2 and Core. Fabric also requires Fabric API. It does not require the Time or
Guide addon at runtime. The compatible AE2 pins may bring GuideME as their own
upstream dependency.

The `ae2issuesmonitor:monitor_without_guide` recipe uses the familiar
`QFQ / FBF / QFQ` shape, with certus quartz in the corners, fluix dust on the
edges, and a vanilla comparator in the center. When the Guide addon is present,
the original `ae2issuesmonitor:monitor` recipe uses the matching Guide book in
the center. Both produce the same Monitor block. English and Ukrainian Monitor
pages are contributed to Guide through Core's chapter registry when Guide is
installed. Guide packages those pages and selects them only while Monitor is
present, so Monitor still starts and operates without that renderer.

Only the owner of an open, live menu may read or locate incidents on its
original AE2 grid. Core resolves and rechecks loaded provider positions.
Monitor sends a bounded highlight solely to that player's connection, and its
client clears the transient effect on disconnect. The legacy combined build
keeps its existing classes and networking path.
