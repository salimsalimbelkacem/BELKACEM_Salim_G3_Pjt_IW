import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { AbstractControl, FormArray, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatRadioModule } from '@angular/material/radio';
import { Question, QuestionRequest } from '../../core/api/api.models';

export interface QuestionEditorDialogData {
  question?: Question | null;
}

function exactlyOneCorrect(control: AbstractControl): ValidationErrors | null {
  const answers = control.get('answers') as FormArray | null;
  if (!answers) return null;
  const correctCount = answers.controls.filter((item) => item.get('correct')?.value === true).length;
  return correctCount === 1 ? null : { exactlyOneCorrect: true };
}

@Component({
  selector: 'app-question-editor-dialog',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatRadioModule,
  ],
  templateUrl: './question-editor-dialog.component.html',
  styleUrl: './question-editor-dialog.component.scss',
})
export class QuestionEditorDialogComponent {
  private readonly fb = inject(FormBuilder);
  private readonly dialogRef = inject(MatDialogRef<QuestionEditorDialogComponent, QuestionRequest | null>);
  readonly data = inject<QuestionEditorDialogData>(MAT_DIALOG_DATA);

  readonly form = this.fb.nonNullable.group(
    {
      prompt: ['', [Validators.required, Validators.maxLength(2000)]],
      explanation: ['', [Validators.maxLength(4000)]],
      answers: this.fb.array([]),
    },
    { validators: exactlyOneCorrect },
  );

  constructor() {
    const question = this.data.question;
    this.form.controls.prompt.setValue(question?.prompt ?? '');
    this.form.controls.explanation.setValue(question?.explanation ?? '');
    if (question?.answers?.length) {
      question.answers.forEach((answer) =>
        this.answers.push(this.fb.nonNullable.group({
          text: [answer.text, [Validators.required, Validators.maxLength(1000)]],
          correct: [answer.correct],
        })),
      );
    } else {
      this.addAnswer(true);
      this.addAnswer(false);
      this.addAnswer(false);
      this.addAnswer(false);
    }
  }

  get answers(): FormArray {
    return this.form.controls.answers;
  }

  answerControl(index: number): AbstractControl {
    return this.answers.at(index);
  }

  addAnswer(correct = false): void {
    if (this.answers.length >= 6) return;
    this.answers.push(
      this.fb.nonNullable.group({
        text: ['', [Validators.required, Validators.maxLength(1000)]],
        correct: [correct],
      }),
    );
    if (correct) {
      this.setCorrect(this.answers.length - 1);
    }
  }

  removeAnswer(index: number): void {
    if (this.answers.length <= 2) return;
    const wasCorrect = this.answers.at(index).get('correct')?.value === true;
    this.answers.removeAt(index);
    if (wasCorrect && this.answers.length) {
      this.setCorrect(0);
    }
  }

  setCorrect(index: number): void {
    this.answers.controls.forEach((control, i) => control.patchValue({ correct: i === index }));
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.dialogRef.close({
      prompt: value.prompt.trim(),
      explanation: value.explanation.trim() || null,
      answers: (value.answers as Array<{ text: string; correct: boolean }>).map((answer) => ({
        text: answer.text.trim(),
        correct: answer.correct,
      })),
    });
  }

  cancel(): void {
    this.dialogRef.close(null);
  }
}
