import { build } from 'esbuild';
import { test } from 'node:test';
import assert from 'node:assert/strict';

// Bundle JSX and React together so these render checks use the same hooks runtime.
const result = await build({
  stdin: {
    contents: `
      import React from 'react';
      import { renderToString } from 'react-dom/server';
      import { PricingDetailsDrawer } from './PricingDetailsDrawer.jsx';
      import { PricingHistoryDrawer } from '../history/PricingHistoryDrawer.jsx';
      import { PricingRowActions } from './PricingRowActions.jsx';
      export function render(props) {
        return renderToString(React.createElement(React.Fragment, null,
          React.createElement(PricingDetailsDrawer, props),
          React.createElement(PricingHistoryDrawer, props),
          React.createElement(PricingRowActions, props)));
      }
    `,
    resolveDir: new URL('.', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1'),
    loader: 'jsx',
  },
  bundle: true,
  platform: 'node',
  format: 'esm',
  write: false,
  packages: 'external',
});
// Resolve external packages from this test's directory, including when loaded as a data URL.
const code = result.outputFiles[0].text.replace(/from "([^".][^"]*)"/g,
  (_, name) => `from ${JSON.stringify(import.meta.resolve(name))}`);
const { render } = await import(`data:text/javascript;base64,${Buffer.from(code).toString('base64')}`);
const data = { versions: [{ id: 'v1', itemId: 'a', cents: 100, effectiveFrom: '2020-01-01', createdAt: '2020-01-01' }] };
for (const module of ['doctor', 'laboratory', 'radiology', 'bed', 'package']) {
  test(`${module}: initial, close, missing ID/data and record switch render safely`, () => {
    for (const props of [
      { open: false, item: null, data },
      { open: true, item: null, data },
      { open: true, item: {}, data },
      { open: true, item: { id: 'a' }, data: null },
      { open: true, item: { id: 'a' }, data },
      { open: false, item: null, data },
      { open: true, item: { id: 'b' }, data },
    ]) assert.doesNotThrow(() => render({ ...props, module, onClose() {} }));
  });
}
