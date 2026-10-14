import type { RouteRecordRaw } from 'vue-router';

// The two screens of the PRD and the "Sobre" page (arquitetura §5.1). Search state lives in the query
// string, so a search can be shared by link and the back button works.
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    children: [
      { path: '', name: 'search', component: () => import('@/pages/CardSearchPage.vue') },
      {
        path: 'cards/:id',
        name: 'card',
        component: () => import('@/pages/CardDetailPage.vue'),
        props: true,
      },
      { path: 'sobre', name: 'about', component: () => import('@/pages/AboutPage.vue') },
    ],
  },

  // Always leave this as last one
  {
    path: '/:catchAll(.*)*',
    component: () => import('@/pages/ErrorNotFound.vue'),
  },
];

export default routes;
