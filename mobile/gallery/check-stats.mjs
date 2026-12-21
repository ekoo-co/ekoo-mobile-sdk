// Checks the stats an SDK really sent against the backoffice's own schema: an event it refuses is lost.
//   STATS_LOG=/tmp/stats.jsonl python3 server.py          (then use a demo app; "stats.jsonl.down" simulates a failure)
//   node check-stats.mjs /tmp/stats.jsonl /path/to/backoffice     (Node 22, with backend/core built)
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { pathToFileURL } from 'node:url'

const [log, backoffice] = process.argv.slice(2)
const schema = resolve(backoffice, 'backend/core/dist/server/logic/entities/widget-stat/widget-stat.definition.js')
const { widgetStatIn } = await import(pathToFileURL(schema).href)

let refused = 0
for (const line of readFileSync(log, 'utf8').split('\n').filter(Boolean)) {
	const event = JSON.parse(line)
	const result = widgetStatIn.safeParse(event)
	const why = result.success ? '' : result.error.issues.map((i) => `${i.path.join('.')}: ${i.message}`).join('; ')
	if (!result.success) refused++
	console.log(result.success ? 'accepted' : 'REFUSED ', event.path, event.stats?.type, why)
}
process.exit(refused ? 1 : 0)
