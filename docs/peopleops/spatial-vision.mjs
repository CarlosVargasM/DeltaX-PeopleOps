export function validateVision(data,hash,w,h){
 if(!data||data.schema!=="deltax-vision-v1"||!/^[a-f0-9]{64}$/.test(hash)||data.image_sha256!==hash||data.width!==w||data.height!==h||!Number.isInteger(w)||!Number.isInteger(h)||w<1||h<1||!Array.isArray(data.segments)||!Array.isArray(data.matches))throw Error("invalid result or image mismatch");
 const label=s=>typeof s==="string"&&s.trim().length>0&&s.length<=120;
 const segments=data.segments.map(s=>{if(!s||!label(s.prompt)||!Number.isFinite(s.score)||s.score<0||s.score>1||!Array.isArray(s.box)||s.box.length!==4||!s.box.every(x=>Number.isFinite(x)&&x>=0&&x<=1)||s.box[0]>=s.box[2]||s.box[1]>=s.box[3]||typeof s.mask!=="string"||!/^[01]{4096}$/.test(s.mask))throw Error("invalid segment");return {prompt:s.prompt,score:s.score,box:s.box.slice(),mask:s.mask}});
 const matches=data.matches.map(s=>{if(!s||!label(s.label)||!Number.isFinite(s.similarity)||s.similarity< -1||s.similarity>1)throw Error("invalid similarity");return {label:s.label,similarity:s.similarity}}).sort((a,b)=>b.similarity-a.similarity);
 return {segments,matches};
}
