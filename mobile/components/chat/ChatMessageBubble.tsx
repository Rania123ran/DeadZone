import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { ChatMessage } from '../../types/chat';
import { AIModeBadge } from './AIModeBadge';
import { ResponseSourceCard } from './ResponseSourceCard';

const timeFormatter = new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' });
const statuses = { answered: 'Answered', unsupported: 'Unsupported question', unavailable: 'Trip needed' };

export function ChatMessageBubble({ message }: { message: ChatMessage }) {
  const { colors } = useAppTheme();
  const user = message.role === 'user';
  const timestamp = Date.parse(message.timestamp);

  return (
    <View style={[styles.row, user && styles.userRow]}>
      {!user && (
        <View style={[styles.avatar, { backgroundColor: colors.selected }]}>
          <Ionicons name="compass-outline" size={19} color={colors.action} />
        </View>
      )}
      <View style={[styles.content, user ? styles.userContent : styles.assistantContent]}>
        <View style={[styles.bubble, user ? styles.userBubble : styles.assistantBubble, {
          backgroundColor: user ? colors.action : colors.surface,
          borderColor: user ? colors.action : colors.border,
        }]}>
          <Text selectable style={[typography.body, { color: user ? colors.onAction : colors.text }]}>{message.content}</Text>
          {message.role === 'assistant' && (
            <>
              <View style={styles.meta}>
                <AIModeBadge mode={message.mode} />
                <Text style={[typography.badge, { color: colors.secondaryText }]}>{statuses[message.status]}</Text>
              </View>
              {message.source && <ResponseSourceCard source={message.source} />}
            </>
          )}
        </View>
        {Number.isFinite(timestamp) && <Text style={[typography.badge, { color: colors.secondaryText }]}>{timeFormatter.format(timestamp)}</Text>}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm },
  userRow: { justifyContent: 'flex-end' },
  avatar: { width: 34, height: 34, borderRadius: radius.pill, alignItems: 'center', justifyContent: 'center' },
  content: { gap: spacing.xs, minWidth: 0 },
  userContent: { maxWidth: '84%', alignItems: 'flex-end' },
  assistantContent: { flexShrink: 1, maxWidth: '90%', alignItems: 'flex-start' },
  bubble: { padding: spacing.md, borderWidth: 1, borderRadius: radius.card, gap: spacing.md, maxWidth: '100%' },
  userBubble: { borderTopRightRadius: spacing.xs },
  assistantBubble: { borderTopLeftRadius: spacing.xs },
  meta: { flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: spacing.sm },
});
