export function coordinates(lat,lon){return Number.isFinite(lat)&&Number.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180}

export function validateMission(input){
 if(!input||input.authorized!==true||typeof input.title!=="string"||!input.title.trim()||input.title.length>80||!Array.isArray(input.stations)||input.stations.length<1)throw Error("invalid mission");
 const codes=new Set();
 const stations=input.stations.map(s=>{
 if(!s||!coordinates(s.lat,s.lon)||!Number.isFinite(s.radius)||s.radius<10||s.radius>100||typeof s.hint!=="string"||!s.hint.trim()||s.hint.length>200||typeof s.code!=="string"||!/^[A-Z0-9-]{4,32}$/.test(s.code)||codes.has(s.code))throw Error("invalid station");
 codes.add(s.code);return {lat:s.lat,lon:s.lon,radius:s.radius,hint:s.hint.trim(),code:s.code};
 });
 return {title:input.title.trim(),authorized:true,stations};
}

export function navigation(position,target){
 if(!coordinates(position?.lat,position?.lon)||!coordinates(target?.lat,target?.lon)||!Number.isFinite(position.accuracy)||position.accuracy<0||!Number.isFinite(target.radius)||target.radius<10||target.radius>100)throw Error("invalid navigation");
 const rad=Math.PI/180,p=position.lat*rad,q=target.lat*rad,d=(target.lon-position.lon)*rad;
 const a=Math.sin((q-p)/2)**2+Math.cos(p)*Math.cos(q)*Math.sin(d/2)**2;
 const distance=6371008.8*2*Math.asin(Math.sqrt(Math.max(0,Math.min(1,a))));
 const bearing=distance<1?null:(Math.atan2(Math.sin(d)*Math.cos(q),Math.cos(p)*Math.sin(q)-Math.sin(p)*Math.cos(q)*Math.cos(d))/rad+360)%360;
 return {distance,bearing,accuracy:position.accuracy,within:distance+position.accuracy<=target.radius};
}

export function validateVisit(mission,index,position,code){
 const m=validateMission(mission);
 if(!Number.isInteger(index)||index<0||index>=m.stations.length)throw Error("invalid checkpoint");
 const target=m.stations[index];
 if(typeof code!=="string"||code.trim().toUpperCase()!==target.code||!navigation(position,target).within)throw Error("checkpoint not verified");
 return index+1;
}
