# Service order and free allowances

Services are ranked within the work they can perform. Tiles cannot replace road matching, and a region boundary cannot establish a municipality visit. This is an operational preference order, not an accuracy benchmark.

| Work | Preferred service | Backups / exhausted allowance |
|---|---|---|
| Street-map display | OpenFreeMap, with bundled styles and native cached tiles | Geoapify raster street tiles through the map gateway, then a local background with saved exploration/roads. Retry the preferred provider after its cooldown. |
| Satellite display | Esri imagery with OpenFreeMap labels | OpenFreeMap streets, then Geoapify streets, then the local progress view. A toast explains a degraded map. |
| Local road matching | Conservative on-device re-drive recognition against previously verified and stored roads; Geoapify for new roads | LocationIQ for a Geoapify outage/exhausted allowance, then persistent GPS queue. Complex or ambiguous traces retry with more evidence; they do not query a second provider for an easier result. |
| Countries / regions | Existing cached boundaries, then the configured OpenStreetMap/Nominatim service | geoBoundaries gbOpen ADM0/ADM1 with exact region-name and containment checks, supported license metadata and bounded downloads; otherwise retain the existing cache and retry later. |
| U.S. municipalities / rewards | Existing official Census TIGERweb checks and verified caches | Saved candidates retry later. Generic region datasets do not replace municipal verification. |
| Place names | Android's system geocoder | Existing official U.S. point lookup. Unverified worldwide town names do not earn town credit. |
| Account API / database | Existing Cloudflare account Worker and Neon Function / PostgreSQL | No database failover or account migration. See the account server setup for deployment and verification. |
| Optional crash diagnostics | Firebase Crashlytics | Reporting is off by default. Firebase initializes for enabled friend alerts with sign-in and Android permission, or separate crash opt-in; notifications never enable crash collection. No Analytics dependency; revocation stops reports and deletes unsent reports. |
| Friend alerts and weekly reminders | Firebase Cloud Messaging; local Android alarms | Both on by default, preserving explicit opt-outs. Friend alerts require sign-in and Android notification permission, with current FID registration and HTTP v1 delivery. Weekly reminders need only notification permission. See [free services](FREE_SERVICES.md). |
| Service controls and monitoring | Cloudflare Workers KV; UptimeRobot | Public provider switches, existing hard quota caps, five-minute checks and owner email alerts; [service status](https://stats.uptimerobot.com/ZT185qP4jc). See [free services](FREE_SERVICES.md). |

## Configuration

- `ROADCONQUEST_MAP_GATEWAY_URL` defaults to the verified `https://roadconquest-maps.22abongiovanni.workers.dev`. Set it empty to disable Geoapify and LocationIQ integrations for a custom build. Keys are never placed in Gradle fields or in the APK.
- `ROADCONQUEST_ACCOUNT_API_URL` keeps its previous default. See the server setup before changing the account ingress.
- The checked-in `app/google-services.json` contains the registered Firebase app's **public client identifiers**, including its Firebase-restricted Android API key. It contains no service-account key or backend credential. [Firebase documents why these identifiers are public](https://firebase.google.com/docs/projects/api-keys). Project: `roadconquest-9f0eb`, Android package: `com.roadconquest.app`.

## Match quality and failure handling

Geoapify uses a different POST and GeoJSON contract. The adapter checks original waypoint ordering and coordinates, requires actual matched points (never interpolated/unmatched points), and maps a single continuous route to the existing snap-distance, speed, continuity, endpoint and detour validation. Multiple disconnected legs and ambiguous/implausible responses remain pending. Its response cache reparses against current point IDs. A valid NoMatch or ambiguous result does not query another provider for an easier match.

Geoapify provides no externally reported confidence probability or explicit ramp maneuver in this response. The existing 0.45 local acceptance threshold is used after geometry validation; it is not presented as a provider-supplied probability. Geometrically confirmed drivable roads, including primary/trunk/motorway, service, unnamed roads and roundabouts, can earn new-road credit. Link ramps, footways and unrecognized classes remain visual-only to avoid unsupported new-road awards. This integration has fixture and network tests, plus a successful live public-example check; it has not established that Geoapify is more accurate than the original matcher on real drives. Verified competition matching stays on its separate server verification path.

HTTP 429, 401/403, 5xx, timeouts and connection failures move to an eligible backup. Retry-After seconds and HTTP dates are respected, up to a day. Providers return in priority order when their cooldown expires. A provider's exhausted budget is never bypassed by changing keys, accounts or forwarding headers.

## Gateway deployment and spending protection

The map Worker enables Cloudflare's native Worker response cache. Identical public Geoapify tile URLs served from that cache bypass Worker execution, Durable Object reservations and provider requests, without caching individual driving traces. Only successful public tile responses advertise a one-day cache lifetime; matching, health and error responses remain `no-store`. Geoapify permits storing/reusing raster tiles. Caching is an optimization rather than a guaranteed hit rate; the existing shared credit caps still apply to cache misses.


`server/maps/wrangler.jsonc` creates a standalone Worker with a small SQLite-backed Durable Object for shared reservations. It does not replace either account Worker or Neon. SQLite-backed Durable Objects are [available on Workers Free](https://developers.cloudflare.com/durable-objects/platform/pricing/).

```powershell
npx wrangler deploy --config server/maps/wrangler.jsonc
npx wrangler secret put GEOAPIFY_API_KEY --config server/maps/wrangler.jsonc
npx wrangler secret put LOCATIONIQ_API_KEY --config server/maps/wrangler.jsonc
```

Both keys belong only in the Worker secret store. The gateway pins the Geoapify upstream hosts and LocationIQ's US matching endpoint, sanitizes requests, rejects upstream Worker client-address claims, strips authentication, limits trace size, refuses redirects, and hides provider error bodies. Android sends GPS in POST bodies to the proxy; LocationIQ's documented upstream API receives coordinates/timestamps in its URL. Matching responses use no-store. Tile responses can be cached for a day. No GPS trace, password or account token is saved in the budget object or application logs. Daily address fingerprints use provider-keyed HMAC and a daily namespace; old counter rows are removed on the next active day.

All installations share **at most 2,700 reserved Geoapify credits per UTC day**, with a 600-credit per-client daily guard and outgoing calls spaced at four/second. Reservations use integer quarter-credit units: up to 100 GPS waypoints cost one credit (200 waypoints cost two credits), while a raster tile costs 0.25 credits. Reservations persist across restarts and count any legacy same-day reservations conservatively. A request reserves allowance before transmission, so canceled/failed calls can consume allowance too. The gateway accepts at most 200 waypoints. The app's normal full live window contains 100 total fixes (one credit); larger supported windows are bounded at 200. This leaves headroom below Geoapify Free's 3,000 daily credits. The cap fails closed if its storage is unavailable. A normal map tile burst waits briefly rather than immediately exhausting its provider. Usage made directly with the same key outside this gateway also consumes Geoapify's allowance.

Firebase is on Spark; Geoapify and LocationIQ are on Free. No payment method, paid tier or automatic upgrade was configured. Cloudflare Workers/DO and Neon still have finite free quotas. Reaching a cap can pause a feature; it cannot create unlimited free capacity. Mapbox and Stadia were excluded because their previously checked map-display/commercial-use restrictions do not fit this app and budget.

## LocationIQ road-matching fallback

LocationIQ's [Free plan](https://locationiq.com/pricing) includes **5,000 requests/day, 2/second and 60/minute** and permits commercial applications with a prominent attribution link. Its [Terms of Use](https://locationiq.com/tos), under Acceptable Use, expressly allow permanent storage of response data; request-response caches on Free are limited to 48 hours. RC's cache lives in memory for at most 60 seconds and reparses responses against current point IDs. Saved matched road output can therefore remain in history. The app includes a visible clickable **Search by LocationIQ.com** link on the driving map and in Settings, plus OpenStreetMap data attribution in map/service credits.

The [matching API](https://docs.locationiq.com/docs/map-matching-api) accepts ordered GPS traces; its [standard routing limit](https://docs.locationiq.com/docs/routing-api) is **25 points/request**. This integration requests driving, GeoJSON step geometry, all input waypoints, timestamps, bounded accuracy radii, gap splitting, and no trace tidying. It keeps the provider's confidence and ambiguous-point markers and uses `RoadGeometryValidator` unchanged. It does not use nearest-road or planned-route responses as evidence of driving. Competition verification remains separate.

Order: **Geoapify → LocationIQ → saved pending GPS**. Only quota/auth/server/transport failures permit failover. A valid NoMatch, ambiguous response, or geometry rejected by local checks does not seek a more permissive provider. After cooldown, Geoapify is preferred again. While LocationIQ is preferred, matching windows shrink to 25 points. If a larger Geoapify attempt fails, eligible fallback receives at most its first 25 points; the rest remain pending. No window is silently downsampled or fanned out into multiple fallback requests. See the matching cadence below. Initial failover can make one primary call and one backup call.

The gateway has a separate persistent LocationIQ budget object: **4,500 requests per UTC day across all installations**, **1,000/client/day**, and one outgoing slot per **1.05 seconds** (below the free second/minute limits). The key is stored only as `LOCATIONIQ_API_KEY`. Budget/storage failures stop requests, and failed/canceled upstream calls may still consume reservations. Direct use of the same key outside this gateway consumes the provider allowance too; its own 429 and Retry-After remain authoritative. The Geoapify credit counter and quarter-credit accounting are independent and preserved across deployment.

## Worldwide boundary availability and scaling

The configured default worldwide administrative boundary provider is the public Nominatim instance (see `OVERLAY_PROVIDER.txt`). Its official usage policy places a **one-request-per-second ceiling on the entire application**, not on each installation, and discourages automated periodic geocoding. Current per-process throttling does not enforce a global multi-user budget. A user-configurable remote endpoint allows replacing the instance without rebuilding the app, but a production-grade shared proxy/cached provider or a provider with sufficient licensed quota must be arranged before promising robust service to hundreds of simultaneous explorers.

References: https://operations.osmfoundation.org/policies/nominatim/ and https://nominatim.org/release-docs/latest/api/Search/

## Matching cadence and capacity planning

The tracking service checks eligible saved roads locally every 30 seconds; this does not consume a provider credit. It preserves uncertain fixes and uses strict contiguous, accurately corroborated evidence before reusing the same saved segment. Local reuse does not create new roads. Normal full live windows are 100 total fixes including context, with a 3.5-minute proportional remote cadence; sparse primary windows retain the seven-minute deadline. The 25-point LocationIQ backup runs at a proportional 52.5-second cadence. Cooldowns, retries, partial matching and service recreation affect actual request timing; the shared Worker allowances remain authoritative. Primary gateway requests allow up to 200 points; each 100 points (or fraction thereof) costs one credit. Unmatched fixes stay saved for later attempts.

Run `node server/tools/driving-capacity.mjs` from the repository root to calculate matching-only scenarios using configured caps. Options include `--fixes-per-hour`, `--hours-per-user`, `--local-share`, `--tile-misses`, `--repair-credits`, `--repair-backup-calls`, and `--budget-fraction`. Estimates are not load tests or promised daily active user capacity. Local share means whole paid matching work avoided, not familiar miles. Actual trip shapes, accuracy, repairs, bursts, tile misses, shared client caps, provider health and other service quotas can reduce capacity. Check current provider allowances separately before changing caps.

## Validation

Run the Android matching, geometry and consent tests, Android lint, and the account server suite. `server/test/maps-gateway.test.mjs` verifies upstream forwarding, persistent quota limits, restricted tiles, secret-safe errors and malformed or untrusted requests without live credentials. Perform real-device and real-drive testing before releasing changes; local fixtures are not proof of worldwide provider accuracy. Preserve the existing public legal disclosures and review Play Data safety if providers or collected data change.
