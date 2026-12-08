import { useMutation } from '@tanstack/react-query';
import { demo } from '@/api/auth';

export function useDemo() {
  return useMutation({
    mutationFn: demo,
  });
}
