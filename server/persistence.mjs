import {DatabaseSync} from 'node:sqlite';
import {chmodSync,mkdirSync,lstatSync} from 'node:fs';
import {dirname,resolve} from 'node:path';
import {createEventStore} from './events.mjs';
// Single running server per database. Demo-only, no credentials or personal data.
export function openPersistentStore(filename){
 if(typeof filename!=='string'||!filename.trim()||filename===':memory:')throw Error('explicit database file required');
 const path=resolve(filename);
 mkdirSync(dirname(path),{recursive:true,mode:0o700});
 try{const stat=lstatSync(path);if(!stat.isFile()||stat.isSymbolicLink())throw Error('database must be a regular file')}catch(e){if(e.code!=='ENOENT')throw e}
 const db=new DatabaseSync(path);
 try{
  chmodSync(path,0o600);
  db.exec("PRAGMA journal_mode=DELETE; PRAGMA synchronous=FULL; PRAGMA busy_timeout=5000; CREATE TABLE IF NOT EXISTS events (sequence INTEGER PRIMARY KEY, country TEXT NOT NULL, event_id TEXT NOT NULL, event_json TEXT NOT NULL, UNIQUE(country,event_id))");
  const rows=db.prepare('SELECT sequence,country,event_id,event_json FROM events ORDER BY sequence').all();
  const initialEvents=rows.map(r=>{const e=JSON.parse(r.event_json);if(e.sequence!==r.sequence||e.country!==r.country||e.id!==r.event_id)throw Error('database event mismatch');return e});
  const insert=db.prepare('INSERT INTO events(sequence,country,event_id,event_json) VALUES (?,?,?,?)');
  const store=createEventStore({initialEvents,persist:event=>insert.run(event.sequence,event.country,event.id,JSON.stringify(event))});
  let closed=false;
  return {store,close(){if(!closed){closed=true;db.close()}}};
 }catch(e){db.close();throw e}
}
