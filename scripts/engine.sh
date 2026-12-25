#!/bin/bash
# Bundles the website's own reading (the source the iPhone app uses too, ios/engine/engine.ts) into this app. Run from the company's workspace
# after any change there; EngineTest then runs the bundle in the app's script engine.
set -e
here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
cd "$here/../../apps/app"
esbuild=node_modules/tsx/node_modules/.bin/esbuild
$esbuild ../../ios/engine/engine.ts --bundle --format=iife --target=es2015 --charset=utf8 --legal-comments=none --tsconfig=tsconfig.json --outfile="$work/engine.js"
node "$here/es5.cjs" "$PWD/node_modules/typescript" "$work/engine.js" "$work/engine5.js"
$esbuild "$work/engine5.js" --minify --target=es5 --charset=utf8 --outfile="$here/../app/src/main/assets/engine.js" --allow-overwrite
