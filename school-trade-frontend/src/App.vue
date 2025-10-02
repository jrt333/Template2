<template>
    <div id="app">
      <router-view :key="$route.fullPath"></router-view>
    </div>
</template>
<style>
:root{
    --nav: #0c1240;
    --line: #3ba7ff;
    --muted: #e5e7eb;
    --page-max-width: 1080px;
}

*, *::before, *::after {
    box-sizing: border-box;
}

html {
    font-size: clamp(14px, 1.1vw + 12px, 16px);
}

body {
    margin: 0;
    font-family: 'Segoe UI', 'Helvetica Neue', Arial, sans-serif;
    background-color: #f6f6f6;
    color: #0f172a;
}

html, body, #app{
    min-height: 100%;
    background-color: #f6f6f6;
}

button, input, textarea, select {
    font: inherit;
}

img {
    max-width: 100%;
    display: block;
}
</style>