# CreaseLive — iPhone-এ অ্যাপ হিসেবে চালানোর সহজ গাইড

এই `web-pwa/` ফোল্ডারটি Android অ্যাপের **একই Firebase অ্যাকাউন্ট ও Firestore ডেটাবেসের** সাথে যুক্ত একটি পূর্ণাঙ্গ **CreaseLive Web App (PWA)**। কোনো Mac বা Xcode ছাড়াই এটি **iPhone-এর Home Screen-এ আসল অ্যাপের মতো** ইনস্টল করে চালানো যাবে।

## ধাপ ১: ফ্রি হোস্টিংয়ে আপলোড করুন (একবারই করতে হবে)
যেহেতু `firebase.json`-এ Hosting সেট করা আছে, কম্পিউটারে নিচের কমান্ডটি চালালেই একটি নিরাপদ HTTPS লিংক তৈরি হবে:

```bash
npx firebase-tools login
npx firebase-tools deploy --only hosting
```

এরপর আপনার লিংক হবে:
`https://gen-lang-client-0744286147.web.app`

*(Firebase Hosting-এ Google Sign-In আগেই অনুমোদিত থাকে। অন্য কোথাও যেমন Netlify Drop-এ আপলোড করলে Firebase Console → Authentication → Settings → Authorized domains-এ সেই ডোমেইনটি যোগ করতে হবে।)*

## ধাপ ২: iPhone-এ ইনস্টল করুন
1. iPhone-এর **Safari** ব্রাউজারে লিংকটি খুলুন।
2. নিচের **Share** আইকনে ট্যাপ করুন।
3. **Add to Home Screen → Add** চাপুন।
4. ব্যস! আপনার iPhone-এর হোম স্ক্রিনে **CreaseLive** আইকন চলে আসবে। Android-এর একই Google অ্যাকাউন্ট দিয়ে লগইন করলেই সব ম্যাচ, স্কোর ও কমেন্ট্রি দুই ফোনেই রিয়েল-টাইমে সিঙ্ক হবে।
