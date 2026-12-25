// The bundled reading, written for Rhino: ES5, with the one date format the reading writes in place of Intl, which Rhino does not have.
// node es5.cjs <typescript package> <in> <out>
const ts = require(process.argv[2]);
const fs = require("fs");
const months = `["January","February","March","April","May","June","July","August","September","October","November","December"]`;
const intl = `if(typeof Intl==="undefined"){var Intl={DateTimeFormat:function(){var m=${months};this.format=function(d){return m[d.getUTCMonth()]+" "+d.getUTCDate()+", "+d.getUTCFullYear()}}}}\n`;
const { outputText } = ts.transpileModule(fs.readFileSync(process.argv[3], "utf8"), {
  compilerOptions: { target: ts.ScriptTarget.ES5, module: ts.ModuleKind.None, ignoreDeprecations: "6.0", downlevelIteration: true },
});
fs.writeFileSync(process.argv[4], intl + outputText);
