// Run from the repository root with node tests/image-picker-hit.cjs.
const assert = require("node:assert/strict");
const java = require("node:fs").readFileSync("app/src/main/java/org/lingua/reader/ImagePickerWeb.java", "utf8");
const hit = java.split('String HIT="""')[1].split('"""')[0];
function tap(...stack) {
    const x = 20, y = 20, innerWidth = 360;
    const document = {elementsFromPoint: () => stack};
    const getComputedStyle = () => ({visibility:"visible", opacity:"1"});
    return eval("(()=>{" + hit);
}
function item(tagName, width, height, src) {
    return {tagName, src, naturalWidth:400, closest(){return null}, contains(other){return this===other},
        getBoundingClientRect:()=>({left:0, top:0, right:width, bottom:height, width,height})};
}
const grid = item("IMG",160,180,"grid");
const photo = item("IMG",320,300,"viewer");
const close = item("SPAN",20,20);
close.closest = () => item("BUTTON",48,48);
assert.equal(tap(close,photo,grid),null);
assert.equal(tap(item("DIV",360,95),grid),null);
assert.equal(tap(item("DIV",160,180),grid)[0],"grid");
assert.equal(tap(photo,grid)[0],"viewer");
assert.equal(tap(item("IMG",36,36),grid),null);
assert.equal(tap(grid)[0],"grid");
