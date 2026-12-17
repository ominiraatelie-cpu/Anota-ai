package com.mercadodasu.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/** Notificação local da conferência do armário, todo dia 30 (hora configurável). */
public class ConferenciaReceiver extends BroadcastReceiver {
  static final String CANAL = "conferencia-armario";

  /** Cria o canal já ao ligar o aviso (não só quando a notificação dispara):
      o canal existe nas Configurações do Android e a notificação do dia 30
      nunca cai em canal inexistente. Idempotente. */
  static void criarCanal(Context ctx) {
    if (Build.VERSION.SDK_INT < 26) return;
    NotificationManager nm = (NotificationManager)
        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm == null) return;
    NotificationChannel canal = new NotificationChannel(CANAL,
        "Conferência do armário", NotificationManager.IMPORTANCE_DEFAULT);
    canal.setDescription("Aviso do dia 30 para conferir o estoque em casa");
    nm.createNotificationChannel(canal);
  }

  @Override public void onReceive(Context ctx, Intent intent) {
    if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
      agendar(ctx);
      return;
    }
    if (avisoDesligado(ctx)) return;
    NotificationManager nm = (NotificationManager)
        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
    criarCanal(ctx);
    Intent abrir = new Intent(ctx, MainActivity.class);
    abrir.putExtra("abrir", "estoque");
    abrir.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    PendingIntent pi = PendingIntent.getActivity(ctx, 30, abrir,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26
        ? new Notification.Builder(ctx, CANAL)
        : new Notification.Builder(ctx);
    b.setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Su, vamos conferir a lista de mercado 🏠")
        .setContentText("Me conta quanto tem no armário que eu monto a pré-lista do mês.")
        .setContentIntent(pi)
        .setAutoCancel(true);
    nm.notify(30, b.build());
    agendar(ctx); // próximo mês
  }

  static int horaConfigurada(Context ctx) {
    SharedPreferences prefs = ctx.getSharedPreferences("mercado", Context.MODE_PRIVATE);
    return prefs.getInt("horaConferencia", 10);
  }

  /** Agenda para o próximo dia 30, no horário configurado (padrão 10h). */
  static boolean avisoDesligado(Context ctx) {
    return "nao".equals(ctx.getSharedPreferences("mercado",
        Context.MODE_PRIVATE).getString("avisoDia30Escolha", null));
  }

  static void agendar(Context ctx) {
    criarCanal(ctx);
    AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
    if (avisoDesligado(ctx)) { // ela desligou no estoque: cancela e não agenda
      Intent intent = new Intent(ctx, ConferenciaReceiver.class);
      PendingIntent pi = PendingIntent.getBroadcast(ctx, 30, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
      am.cancel(pi);
      return;
    }
    Calendar cal = Calendar.getInstance();
    cal.set(Calendar.HOUR_OF_DAY, horaConfigurada(ctx));
    cal.set(Calendar.MINUTE, 0);
    cal.set(Calendar.SECOND, 0);
    cal.set(Calendar.MILLISECOND, 0);
    cal.set(Calendar.DAY_OF_MONTH, Math.min(30,
        cal.getActualMaximum(Calendar.DAY_OF_MONTH)));
    if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
      cal.add(Calendar.MONTH, 1);
      cal.set(Calendar.DAY_OF_MONTH, Math.min(30,
          cal.getActualMaximum(Calendar.DAY_OF_MONTH)));
    }
    Intent intent = new Intent(ctx, ConferenciaReceiver.class);
    PendingIntent pi = PendingIntent.getBroadcast(ctx, 30, intent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    try {
      if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
      }
    } catch (Exception e) {
      try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi); }
      catch (Exception ignored) {}
    }
  }
}
