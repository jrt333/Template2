<template>
    <div class="main-container">
        <div class="main-content">
            <slot></slot>
        </div>
    </div>
</template>

<script>
    export default {
        name: "PageBody"
    }
</script>

<style scoped>
    .main-container{
        margin-top: 72px;
        display: flex;
        justify-content: center;
        padding: clamp(12px, 3vw, 32px) clamp(12px, 4vw, 48px) 48px;
    }
    .main-content{
        width: min(var(--page-max-width), 100%);
        background-color: #ffffff;
        min-height: calc(100vh - 160px);
        border-radius: 18px;
        box-shadow: 0 14px 45px rgba(15, 23, 42, 0.08);
        overflow: hidden;
    }

    @media (max-width: 960px) {
        .main-container {
            margin-top: 68px;
            padding: clamp(12px, 4vw, 32px);
        }

        .main-content {
            border-radius: 16px;
        }
    }

    @media (max-width: 640px) {
        .main-container {
            margin-top: 64px;
            padding: clamp(10px, 5vw, 24px) clamp(10px, 6vw, 28px) 32px;
        }

        .main-content {
            min-height: calc(100vh - 120px);
            border-radius: 14px;
            box-shadow: 0 10px 28px rgba(15, 23, 42, 0.12);
        }
    }

    @media (max-width: 420px) {
        .main-container {
            margin-top: 60px;
            padding: clamp(8px, 6vw, 24px) clamp(8px, 7vw, 20px) 24px;
        }

        .main-content {
            border-radius: 12px;
        }

    }
</style>