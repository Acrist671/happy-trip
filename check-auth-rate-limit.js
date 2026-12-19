import http from 'k6/http';
import { check } from 'k6';

export const options = {
  vus: 1,
  iterations: 1,
  batchPerHost: 8,
  thresholds: { checks: ['rate==1'] },
};

http.setResponseCallback(http.expectedStatuses(400, 403, 429));

export default function () {
  const routes = [
    { name: 'login', normalStatus: 403 },
    { name: 'register', normalStatus: 400 },
  ];

  for (const { name, normalStatus } of routes) {
    const url = 'http://127.0.0.1:3000/api/v1/auth/' + name;
    const batch = Array.from({ length: 8 }, () => ({
      method: 'POST',
      url,
      body: '{}',
      params: {
        headers: { 'Content-Type': 'application/json' },
        timeout: '3s',
        redirects: 0,
      },
    }));

    const statuses = http.batch(batch).map((response) => response.status);
    console.log(`${name}: ${statuses.join(', ')}`);
    check(statuses, {
      [`${name}: got both ${normalStatus} and 429`]: (codes) =>
        codes.includes(normalStatus) && codes.includes(429),
      [`${name}: no unexpected status`]: (codes) =>
        codes.every((code) => code === normalStatus || code === 429),
    });
  }
}
