<template>
  <main class="demoguard-admin-shell">
    <div class="demoguard-admin-shell-inner">
      <header class="demoguard-admin-header">
        <div>
          <h1 class="demoguard-admin-title">演示站防护</h1>
          <p class="demoguard-admin-subtitle">控制台高风险操作拦截</p>
        </div>
        <span class="demoguard-admin-state">默认关闭</span>
      </header>

      <section class="demoguard-admin-grid" aria-label="演示站防护概览">
        <article class="demoguard-admin-panel">
          <span class="demoguard-admin-panel__label">角色识别</span>
          <strong class="demoguard-admin-panel__value">配置项</strong>
          <p class="demoguard-admin-panel__desc">匹配当前登录用户的 authorities。</p>
        </article>

        <article class="demoguard-admin-panel">
          <span class="demoguard-admin-panel__label">保护路径</span>
          <strong class="demoguard-admin-panel__value">/apis/**</strong>
          <p class="demoguard-admin-panel__desc">放行插件自身 Console API。</p>
        </article>

        <article class="demoguard-admin-panel">
          <span class="demoguard-admin-panel__label">危险方法</span>
          <strong class="demoguard-admin-panel__value">POST PUT PATCH DELETE</strong>
          <p class="demoguard-admin-panel__desc">读取类请求不拦截。</p>
        </article>
      </section>
    </div>
  </main>
</template>
