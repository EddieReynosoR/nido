import { expect, it } from 'vitest';

it('fails on purpose', () => {
  expect.fail('Checking the pull request gate');
});
