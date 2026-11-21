package com.deadzone.core.data.db;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class LogDao_Impl implements LogDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<RunLogEntity> __insertionAdapterOfRunLogEntity;

  public LogDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfRunLogEntity = new EntityInsertionAdapter<RunLogEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `logs` (`id`,`timestamp`,`question`,`tripId`,`path`,`status`,`latencyMs`,`retrievedFactIdsJson`,`verdict`,`guardDowngrade`,`guardError`) VALUES (?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final RunLogEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindLong(2, entity.getTimestamp());
        statement.bindString(3, entity.getQuestion());
        statement.bindString(4, entity.getTripId());
        statement.bindString(5, entity.getPath());
        statement.bindString(6, entity.getStatus());
        statement.bindLong(7, entity.getLatencyMs());
        statement.bindString(8, entity.getRetrievedFactIdsJson());
        if (entity.getVerdict() == null) {
          statement.bindNull(9);
        } else {
          statement.bindString(9, entity.getVerdict());
        }
        final int _tmp = entity.getGuardDowngrade() ? 1 : 0;
        statement.bindLong(10, _tmp);
        if (entity.getGuardError() == null) {
          statement.bindNull(11);
        } else {
          statement.bindString(11, entity.getGuardError());
        }
      }
    };
  }

  @Override
  public Object insertLog(final RunLogEntity log, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfRunLogEntity.insert(log);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object getLogsForTrip(final String tripId,
      final Continuation<? super List<RunLogEntity>> $completion) {
    final String _sql = "SELECT * FROM logs WHERE tripId = ? ORDER BY timestamp DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, tripId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<RunLogEntity>>() {
      @Override
      @NonNull
      public List<RunLogEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfQuestion = CursorUtil.getColumnIndexOrThrow(_cursor, "question");
          final int _cursorIndexOfTripId = CursorUtil.getColumnIndexOrThrow(_cursor, "tripId");
          final int _cursorIndexOfPath = CursorUtil.getColumnIndexOrThrow(_cursor, "path");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfLatencyMs = CursorUtil.getColumnIndexOrThrow(_cursor, "latencyMs");
          final int _cursorIndexOfRetrievedFactIdsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "retrievedFactIdsJson");
          final int _cursorIndexOfVerdict = CursorUtil.getColumnIndexOrThrow(_cursor, "verdict");
          final int _cursorIndexOfGuardDowngrade = CursorUtil.getColumnIndexOrThrow(_cursor, "guardDowngrade");
          final int _cursorIndexOfGuardError = CursorUtil.getColumnIndexOrThrow(_cursor, "guardError");
          final List<RunLogEntity> _result = new ArrayList<RunLogEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final RunLogEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final String _tmpQuestion;
            _tmpQuestion = _cursor.getString(_cursorIndexOfQuestion);
            final String _tmpTripId;
            _tmpTripId = _cursor.getString(_cursorIndexOfTripId);
            final String _tmpPath;
            _tmpPath = _cursor.getString(_cursorIndexOfPath);
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final long _tmpLatencyMs;
            _tmpLatencyMs = _cursor.getLong(_cursorIndexOfLatencyMs);
            final String _tmpRetrievedFactIdsJson;
            _tmpRetrievedFactIdsJson = _cursor.getString(_cursorIndexOfRetrievedFactIdsJson);
            final String _tmpVerdict;
            if (_cursor.isNull(_cursorIndexOfVerdict)) {
              _tmpVerdict = null;
            } else {
              _tmpVerdict = _cursor.getString(_cursorIndexOfVerdict);
            }
            final boolean _tmpGuardDowngrade;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfGuardDowngrade);
            _tmpGuardDowngrade = _tmp != 0;
            final String _tmpGuardError;
            if (_cursor.isNull(_cursorIndexOfGuardError)) {
              _tmpGuardError = null;
            } else {
              _tmpGuardError = _cursor.getString(_cursorIndexOfGuardError);
            }
            _item = new RunLogEntity(_tmpId,_tmpTimestamp,_tmpQuestion,_tmpTripId,_tmpPath,_tmpStatus,_tmpLatencyMs,_tmpRetrievedFactIdsJson,_tmpVerdict,_tmpGuardDowngrade,_tmpGuardError);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getRecentLogs(final int limit,
      final Continuation<? super List<RunLogEntity>> $completion) {
    final String _sql = "SELECT * FROM logs ORDER BY timestamp DESC LIMIT ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, limit);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<RunLogEntity>>() {
      @Override
      @NonNull
      public List<RunLogEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfQuestion = CursorUtil.getColumnIndexOrThrow(_cursor, "question");
          final int _cursorIndexOfTripId = CursorUtil.getColumnIndexOrThrow(_cursor, "tripId");
          final int _cursorIndexOfPath = CursorUtil.getColumnIndexOrThrow(_cursor, "path");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfLatencyMs = CursorUtil.getColumnIndexOrThrow(_cursor, "latencyMs");
          final int _cursorIndexOfRetrievedFactIdsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "retrievedFactIdsJson");
          final int _cursorIndexOfVerdict = CursorUtil.getColumnIndexOrThrow(_cursor, "verdict");
          final int _cursorIndexOfGuardDowngrade = CursorUtil.getColumnIndexOrThrow(_cursor, "guardDowngrade");
          final int _cursorIndexOfGuardError = CursorUtil.getColumnIndexOrThrow(_cursor, "guardError");
          final List<RunLogEntity> _result = new ArrayList<RunLogEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final RunLogEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final String _tmpQuestion;
            _tmpQuestion = _cursor.getString(_cursorIndexOfQuestion);
            final String _tmpTripId;
            _tmpTripId = _cursor.getString(_cursorIndexOfTripId);
            final String _tmpPath;
            _tmpPath = _cursor.getString(_cursorIndexOfPath);
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final long _tmpLatencyMs;
            _tmpLatencyMs = _cursor.getLong(_cursorIndexOfLatencyMs);
            final String _tmpRetrievedFactIdsJson;
            _tmpRetrievedFactIdsJson = _cursor.getString(_cursorIndexOfRetrievedFactIdsJson);
            final String _tmpVerdict;
            if (_cursor.isNull(_cursorIndexOfVerdict)) {
              _tmpVerdict = null;
            } else {
              _tmpVerdict = _cursor.getString(_cursorIndexOfVerdict);
            }
            final boolean _tmpGuardDowngrade;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfGuardDowngrade);
            _tmpGuardDowngrade = _tmp != 0;
            final String _tmpGuardError;
            if (_cursor.isNull(_cursorIndexOfGuardError)) {
              _tmpGuardError = null;
            } else {
              _tmpGuardError = _cursor.getString(_cursorIndexOfGuardError);
            }
            _item = new RunLogEntity(_tmpId,_tmpTimestamp,_tmpQuestion,_tmpTripId,_tmpPath,_tmpStatus,_tmpLatencyMs,_tmpRetrievedFactIdsJson,_tmpVerdict,_tmpGuardDowngrade,_tmpGuardError);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
