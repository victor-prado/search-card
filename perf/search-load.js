// Teste de carga da API de busca (tarefa 16) — k6, contra um backend com o catálogo completo.
//
//   ./gradlew bootRun                      # com o catálogo carregado (SYNC_RUN_ON_STARTUP=true na 1ª vez)
//   docker run --rm -i --network host -e API=http://localhost:8080 grafana/k6:1.3.0 run - < perf/search-load.js
//
// Cada usuário virtual imita uma visita: digita um nome (autocomplete a cada letra, a partir da 2ª),
// faz uma busca com filtros, abre o detalhe de um resultado e a tendência de preço. Resultados em
// docs/performance.md.
import http from 'k6/http';
import { check, sleep } from 'k6';

const API = __ENV.API || 'http://localhost:8080';
const VUS = Number(__ENV.VUS || 100);

export const options = {
  scenarios: {
    visitors: {
      executor: 'ramping-vus',
      stages: [
        { duration: '20s', target: VUS },
        { duration: '60s', target: VUS },
        { duration: '10s', target: 0 },
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{endpoint:autocomplete}': ['p(95)<200'],
    'http_req_duration{endpoint:search}': ['p(95)<500'],
    'http_req_duration{endpoint:detail}': ['p(95)<500'],
    'http_req_duration{endpoint:prices}': ['p(95)<500'],
  },
};

const NAMES = [
  'lightning bolt', 'black lotus', 'counterspell', 'sol ring', 'atraxa', 'jace', 'delver',
  'blak lotus', 'swords plowshares', 'thoughtseize', 'llanowar', 'teferi', 'stomp', 'brainstorm',
];
const SEARCHES = [
  'q=dragon',
  'text=%22draw%20a%20card%22',
  'text=flying&colors=W&sort=price&dir=desc',
  'type=legendary%20creature&identity=U,G&format=commander',
  'format=standard&sort=released&dir=desc',
  'colors=R&type=instant&cmcMax=2&rarity=common,uncommon',
  'format=vintage&legality=restricted',
  'sort=name',
  'sort=price&dir=desc&page=50',
  'q=goblin&format=pauper&size=50',
];

const pick = (list) => list[Math.floor(Math.random() * list.length)];

function get(path, endpoint) {
  const res = http.get(`${API}${path}`, { tags: { endpoint } });
  check(res, { [`${endpoint} 200`]: (r) => r.status === 200 });
  return res;
}

export default function () {
  const name = pick(NAMES);
  for (let i = 2; i <= name.length; i++) {
    get(`/api/cards/autocomplete?q=${encodeURIComponent(name.slice(0, i))}`, 'autocomplete');
    sleep(0.1);
  }

  const results = get(`/api/cards/search?${pick(SEARCHES)}`, 'search').json('content') || [];
  sleep(1);

  if (results.length > 0) {
    const id = pick(results).id;
    get(`/api/cards/${id}`, 'detail');
    get(`/api/cards/${id}/prices?days=${pick([30, 90, 365])}`, 'prices');
  }
  sleep(2);
}
