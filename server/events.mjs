export function createEventStore({initialEvents=[],persist=()=>{}}={}){
 const countries=["SV","PE","DO","PA"],kinds=["check-in","assistance","sensor","acknowledge"],events=[],byId=new Map(),copy=e=>JSON.parse(JSON.stringify(e));
 let replaying=true;
 function append(client,country,input){
  if(!countries.includes(country)||typeof client!=="string"||!/^DEMO-[A-Z0-9-]{1,24}$/.test(client)||!input||typeof input.id!=="string"||!/^DEMO-[A-Z0-9-]{1,40}$/.test(input.id)||!kinds.includes(input.kind))throw Error("invalid event");
  const p=input.payload||{};let payload;
  if(input.kind==="sensor"){if(!Number.isFinite(p.ppm)||p.ppm<0||p.ppm>1000000)throw Error("invalid sensor");payload={ppm:p.ppm,origin:"synthetic"}}
  else if(input.kind==="assistance"){if(!["water","food","shelter","agriculture"].includes(p.need))throw Error("invalid assistance");payload={need:p.need}}
  else if(input.kind==="acknowledge"){if(typeof p.eventId!=="string"||!/^DEMO-[A-Z0-9-]{1,40}$/.test(p.eventId)||!events.some(e=>e.country===country&&e.id===p.eventId))throw Error("invalid reference");payload={eventId:p.eventId}}
  else{payload={status:"available"}}
  const key=country+":"+input.id,previous=byId.get(key);
  if(previous){if(previous.client!==client||previous.kind!==input.kind||JSON.stringify(previous.payload)!==JSON.stringify(payload))throw Error("event conflict");return {event:copy(previous),duplicate:true}}
  const event={sequence:events.length+1,id:input.id,client,country,kind:input.kind,payload,origin:"synthetic"};
  if(!replaying){try{persist(copy(event))}catch(cause){const e=new Error("storage unavailable",{cause});e.code="STORAGE_UNAVAILABLE";throw e}}
  events.push(event);byId.set(key,event);return {event:copy(event),duplicate:false};
 }
 function read(country,after=0){if(!countries.includes(country)||!Number.isSafeInteger(after)||after<0)throw Error("invalid cursor");return events.filter(e=>e.country===country&&e.sequence>after).slice(0,100).map(copy)}
 if(!Array.isArray(initialEvents))throw Error("invalid stored events");
 for(const row of initialEvents){
  if(!row||row.sequence!==events.length+1||row.origin!=="synthetic")throw Error("invalid stored sequence");
  const result=append(row.client,row.country,row);
  if(result.duplicate||JSON.stringify(result.event)!==JSON.stringify(row))throw Error("invalid stored event");
 }
 replaying=false;
 return {append,read};
}
