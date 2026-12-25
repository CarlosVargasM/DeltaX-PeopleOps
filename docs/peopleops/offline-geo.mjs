export function readLayer(raw){
 const types=["road","path","bridge","parcel","water","food","clinic","shelter","community"];
 if(!raw||raw.type!=="FeatureCollection"||!Array.isArray(raw.features)||raw.features.length<1)throw Error("invalid collection");
 const point=p=>{if(!Array.isArray(p)||p.length!==2||!p.every(Number.isFinite)||Math.abs(p[0])>180||Math.abs(p[1])>90)throw Error("invalid coordinate");return [...p]};
 const line=p=>{if(!Array.isArray(p)||p.length<2)throw Error("invalid line");return p.map(point)};
 const ring=p=>{const r=line(p);if(r.length<4||r[0][0]!==r.at(-1)[0]||r[0][1]!==r.at(-1)[1])throw Error("invalid ring");return r};
 const ids=new Set();
 const features=raw.features.map(f=>{
  const p=f?.properties,g=f?.geometry;
  if(f?.type!=="Feature"||!p||!g||typeof p.id!=="string"||!/^[A-Z0-9-]{1,40}$/.test(p.id)||ids.has(p.id)||!types.includes(p.kind))throw Error("invalid infrastructure feature");
  ids.add(p.id);
  let coordinates;
  if(g.type==="Point"){coordinates=point(g.coordinates)}
  else if(g.type==="LineString"){coordinates=line(g.coordinates)}
  else if(g.type==="Polygon"){if(!Array.isArray(g.coordinates)||!g.coordinates.length)throw Error("invalid polygon");coordinates=g.coordinates.map(ring)}
  else throw Error("unsupported geometry");
  return {type:"Feature",properties:{id:p.id,kind:p.kind},geometry:{type:g.type,coordinates}};
 });
 return {type:"FeatureCollection",features};
}

export function plotLayer(raw,width=800,height=500){
 const layer=readLayer(raw),all=layer.features.flatMap(f=>f.geometry.type==="Point"?[f.geometry.coordinates]:f.geometry.type==="LineString"?f.geometry.coordinates:f.geometry.coordinates.flat());
 if(!Number.isFinite(width)||!Number.isFinite(height)||width<=40||height<=40)throw Error("invalid viewport");
 let xmin=180,xmax=-180,ymin=90,ymax=-90;
 for(const [x,y] of all){xmin=Math.min(xmin,x);xmax=Math.max(xmax,x);ymin=Math.min(ymin,y);ymax=Math.max(ymax,y)}
 if(xmax-xmin>180)throw Error("antimeridian not supported");
 const sx=Math.max(.00001,Math.cos((ymin+ymax)/2*Math.PI/180)),dx=Math.max((xmax-xmin)*sx,1e-9),dy=Math.max(ymax-ymin,1e-9);
 const scale=Math.min((width-40)/dx,(height-40)/dy);
 const project=([x,y])=>[width/2+(x-(xmin+xmax)/2)*sx*scale,height/2-(y-(ymin+ymax)/2)*scale];
 return layer.features.map(f=>({id:f.properties.id,kind:f.properties.kind,type:f.geometry.type,points:f.geometry.type==="Point"?project(f.geometry.coordinates):f.geometry.type==="LineString"?f.geometry.coordinates.map(project):f.geometry.coordinates.map(r=>r.map(project))}));
}

export function validateDemoHistory(raw){
 if(!Array.isArray(raw))throw Error("invalid history");
 const ids=new Set();
 return raw.map((e,i)=>{
  if(!e||e.id!=="DEMO-E"+(i+1)||ids.has(e.id))throw Error("invalid event id");ids.add(e.id);
  const p=e.payload||{};
  if(i===0&&e.kind==="person"&&p.personId==="DEMO-V1"&&p.role==="volunteer")return {id:e.id,kind:e.kind,payload:{personId:p.personId,role:p.role}};
  if(i===1&&e.kind==="request"&&p.requestId==="DEMO-R1"&&p.country==="SV"&&p.need==="water"&&p.priority==="urgent")return {id:e.id,kind:e.kind,payload:{requestId:p.requestId,country:p.country,need:p.need,priority:p.priority}};
  if(i>=2&&["assign","release","complete"].includes(e.kind)&&p.requestId==="DEMO-R1"&&p.personId==="DEMO-V1")return {id:e.id,kind:e.kind,payload:{requestId:p.requestId,personId:p.personId}};
  throw Error("non-demo event");
 });
}
