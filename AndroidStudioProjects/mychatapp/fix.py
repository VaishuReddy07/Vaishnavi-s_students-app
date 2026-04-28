f=open('app/src/main/res/values/themes.xml','w')
f.write('<resources><style name="Theme.MyChat" parent="android:Theme.Material.Light.NoActionBar" /></resources>')
f.close()

f=open('app/src/main/res/values-night/themes.xml','w')
f.write('<resources><style name="Theme.MyChat" parent="android:Theme.Material.Light.NoActionBar" /></resources>')
f.close()

f=open('build.gradle.kts','w')
f.write('plugins {\n    alias(libs.plugins.android.application) apply false\n    alias(libs.plugins.kotlin.android) apply false\n    alias(libs.plugins.kotlin.compose) apply false\n}')
f.close()

print('All done!')