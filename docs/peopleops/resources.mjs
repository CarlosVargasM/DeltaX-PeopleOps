export function inventoryStart(){
 return {items:{water:{unit:"L",stock:120},food:{unit:"kg",stock:50},shelter:{unit:"kit",stock:12},agriculture:{unit:"kit",stock:8},medical:{unit:"kit",stock:6}},deliveries:[],requests:{"DEMO-R1":{kind:"water",requested:40,delivered:0}}};
}

export function deliver(state,event){
 if(!event||typeof event.id!=="string"||!/^DEMO-D[1-9][0-9]{0,8}$/.test(event.id)||state.deliveries.some(d=>d.id===event.id))throw Error("invalid or duplicate delivery");
 const r=Object.hasOwn(state.requests,event.requestId)?state.requests[event.requestId]:null;
 if(!r||r.kind!==event.kind||!Object.hasOwn(state.items,event.kind))throw Error("request or resource mismatch");
 const i=state.items[event.kind],q=event.quantity;
 if(!Number.isSafeInteger(q)||q<=0||q>i.stock||q>r.requested-r.delivered)throw Error("invalid quantity or insufficient balance");
 return {items:{...state.items,[event.kind]:{...i,stock:i.stock-q}},requests:{...state.requests,[event.requestId]:{...r,delivered:r.delivered+q}},deliveries:[...state.deliveries,{id:event.id,requestId:event.requestId,kind:event.kind,quantity:q,unit:i.unit}]};
}

export function restoreInventory(events){
 if(!Array.isArray(events))throw Error("invalid delivery history");
 return events.reduce(deliver,inventoryStart());
}
