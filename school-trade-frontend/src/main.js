import Vue from 'vue';
import App from './App.vue';
import router from './router';
import ElementUI from 'element-ui';
import $ from 'jquery'
import 'element-ui/lib/theme-chalk/index.css';
import 'babel-polyfill';

import api from './api/index.js';
import { startGoogleOAuth } from './utils/googleAuth';
Vue.prototype.$api = api;

let globalData={
    userInfo:{
        nickname:''
    }
};
let sta={
    isLogin:false,
    adminName:''
};
Vue.prototype.$sta = sta;

Vue.prototype.$globalData=globalData;

Vue.config.productionTip = false;

Vue.use(ElementUI, {
    size: 'medium'
});


router.beforeEach((to, from, next) => {
    document.title = `${to.meta.title}`;
    // console.log(to.path,'userInfo:',Vue.prototype.$globalData.userInfo);
    const nickname = Vue.prototype.$globalData.userInfo.nickname;
    const needLogin = !nickname && (to.path === '/me'
        || to.path === '/message'
        || to.path === '/release'
        || to.path === '/order');

    if (!needLogin) {
        next();
        return;
    }
    api.getUserInfo().then(res=>{
        console.log('getUserInfo:',res);
        if(res.status_code!==1){
            const back = to.fullPath || '/index';
            startGoogleOAuth(back);
        }else {
            if (res.data && res.data.signInTime) {
                res.data.signInTime=res.data.signInTime.substring(0,10);
            }
            Vue.prototype.$globalData.userInfo=res.data;
            next();
        }
    }).catch(e=>{
        const back = to.fullPath || '/index';
        startGoogleOAuth(back);
    });
});

new Vue({
    router,
    render: h => h(App)
}).$mount('#app');
