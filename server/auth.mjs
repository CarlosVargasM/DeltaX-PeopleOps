export function normalizeClients(clients){
 const countries=["SV","PE","DO","PA"],roles=["coordinator","field","sensor","observer"];
 if(!Array.isArray(clients)||clients.length<2)throw Error("invalid clients");
 const clean=clients.map(c=>{
  if(!c||typeof c.id!=="string"||!/^DEMO-[A-Z0-9-]{1,24}$/.test(c.id)||typeof c.token!=="string"||!/^[A-Za-z0-9_-]{32,128}$/.test(c.token)||!countries.includes(c.country))throw Error("invalid client");
  const role=c.role??"coordinator";if(!roles.includes(role))throw Error("invalid role");
  return {id:c.id,token:c.token,country:c.country,role};
 });
 if(new Set(clean.map(c=>c.id)).size!==clean.length||new Set(clean.map(c=>c.token)).size!==clean.length)throw Error("duplicate credentials");
 return clean;
}

export function canPublish(role,kind){
 const allowed={coordinator:["check-in","assistance","sensor","acknowledge"],field:["check-in","assistance","acknowledge"],sensor:["sensor"],observer:[]};
 return Object.hasOwn(allowed,role)&&allowed[role].includes(kind);
}
