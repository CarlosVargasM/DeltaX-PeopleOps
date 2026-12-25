export function initialIncidents(){return {incidents:{},events:[]}}

export function applyIncident(state,event){
 if(!event||typeof event.id!=="string"||!/^DEMO-I-E[1-9][0-9]{0,6}$/.test(event.id)||state.events.some(e=>e.id===event.id))throw Error("invalid or duplicate event");
 const p=event.payload||{},id=p.incidentId;
 if(typeof id!=="string"||!/^DEMO-I[1-9][0-9]{0,6}$/.test(id))throw Error("invalid incident ID");
 const current=state.incidents[id];let updated,clean;
 if(event.kind==="report"){
  if(current||!["SV","PE","DO","PA"].includes(p.country)||!["flood","fire","blocked-access","medical-assistance","water-shortage"].includes(p.category)||!["routine","urgent"].includes(p.priority))throw Error("invalid report");
  clean={incidentId:id,country:p.country,category:p.category,priority:p.priority};
  updated={country:p.country,category:p.category,priority:p.priority,status:"reported"};
 }else{
  const transitions={acknowledge:["reported","acknowledged"],respond:["acknowledged","responding"],resolve:["responding","resolved"]};
  const t=Object.hasOwn(transitions,event.kind)?transitions[event.kind]:null;
  if(!current||!t||current.status!==t[0])throw Error("invalid transition");
  clean={incidentId:id};updated={...current,status:t[1]};
 }
 return {incidents:{...state.incidents,[id]:updated},events:[...state.events,{id:event.id,kind:event.kind,payload:clean}]};
}

export function restoreIncidents(events){
 if(!Array.isArray(events))throw Error("invalid history");
 return events.reduce(applyIncident,initialIncidents());
}
