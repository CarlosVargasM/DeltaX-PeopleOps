export function associateGeometry(data,hash,w,h,segments){
 if(!data||data.schema!=="deltax-registered-points-v1"||! /^[a-f0-9]{64}$/.test(hash)||data.image_sha256!==hash||data.width!==w||data.height!==h||data.units!=="m"||!["calibrated-rgbd","photogrammetry-projection","synthetic-test"].includes(data.source)||!Array.isArray(data.points)||!data.points.length||!Array.isArray(segments))throw Error("invalid registered geometry");
 if(!segments.every(s=>s&&typeof s.prompt==="string"&&Number.isFinite(s.score)&&/^[01]{4096}$/.test(s.mask)))throw Error("invalid segments");
 const counts=segments.map(s=>({prompt:s.prompt,count:0}));let ambiguous=0,unmatched=0;
 const points=data.points.map(p=>{if(!p||![p.x,p.y,p.z].every(v=>Number.isFinite(v)&&Math.abs(v)<=10000000)||![p.u,p.v].every(v=>Number.isFinite(v)&&v>=0&&v<1))throw Error("invalid point");
 const i=Math.floor(p.v*64)*64+Math.floor(p.u*64),hits=[];segments.forEach((s,j)=>{if(s.mask[i]==="1")hits.push(j)});
 if(!hits.length)unmatched++;if(hits.length>1)ambiguous++;for(const j of hits)counts[j].count++;
 return {x:p.x,y:p.y,z:p.z,segments:hits};
 });return {source:data.source,points,counts,ambiguous,unmatched};
}
