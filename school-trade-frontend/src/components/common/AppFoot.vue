<template>
    <div class="foot-container">
        <div class="author">UOA Second Hand Exchange Web</div>
    </div>
</template>

<script>
    export default {
        name: "Foot"
    }
</script>

<style scoped>
    .foot-container {
        width: 100%;
        display: flex;
        justify-content: center;
        align-items: center;
        min-height: clamp(40px, 8vw, 64px);
        padding: clamp(12px, 3vw, 18px) 0;
    }

    .author {
        color: #6b7280;
        font-size: clamp(13px, 1vw + 11px, 15px);
        letter-spacing: 0.02em;
    }
</style>
